package br.com.mineflux.client;

import br.com.mineflux.core.qa.AdminRequestIdentity;
import br.com.mineflux.core.qa.QaViews;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.net.TestNet;
import br.com.mineflux.sanctuary.SanctuaryWorld;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** One explicit local QA tour. Server remains the sole travel authority; no player or world writes here. */
final class QaPhotoTour {
    private static final long SECOND=1_000_000_000L;
    private static final ExecutorService IO=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"MineFlux photo I/O");t.setDaemon(true);return t;});
    private static QaPhotoTour active;
    // At most one unfinished disk transaction, even after the UI has detached from a hung device.
    private static CompletableFuture<?> draining;
    private static final long IO_LIMIT=60*SECOND, RUN_LIMIT=12*60*SECOND;
    private enum Phase {OPEN, NEXT, ACK, RENDER, WRITE, FINISH}
    private final ClientPacketListener connection;
    private final UUID actor;
    private final List<QaViews.View> locations=QaViews.all().stream().filter(v->!v.manual()).toList();
    private final Map<String,String> results=new LinkedHashMap<>();
    private final boolean originalHidden;
    private Phase phase=Phase.OPEN;
    private QaPhotoStore store;
    private CompletableFuture<?> pendingIo;
    private QaViews.View view;
    private ResourceKey<Level> origin;
    private LocalPlayer originActor,lastActor;
    private String request="",stop="";
    private int index,frames,waitRetries;
    private long due,readySince,nextAllowed,ioDue;
    private final long started=System.nanoTime();
    private Vec3 heldPosition;
    private float heldYaw,heldPitch;
    private ResourceKey<Level> heldDimension;
    private boolean hiddenByUs;
    private QaPhotoTour(Minecraft mc) {
        connection=mc.getConnection();actor=mc.player.getUUID();lastActor=mc.player;originalHidden=mc.options.hideGui;
    }
    static boolean running(){return active!=null||draining!=null&&!draining.isDone();}
    static Component t(String k,Object... args){return Component.translatable("qa.mineflux.photo."+k,args);}
    private static void say(Minecraft mc,Component m){if(mc.player!=null)mc.gui.getChat().addMessage(m);}
    static void start(Minecraft mc){
        if(running()||mc.player==null||mc.level==null||mc.getConnection()==null)return;
        if(!mc.options.getCameraType().isFirstPerson()){say(mc,t("first_person"));return;}
        var tour=new QaPhotoTour(mc);active=tour;
        mc.setScreen(null);
        tour.hiddenByUs=!tour.originalHidden;if(tour.hiddenByUs)mc.options.hideGui=true;
        tour.rememberPose(mc);tour.ioDue=System.nanoTime()+IO_LIMIT;tour.nextAllowed=System.nanoTime()+SECOND/2;
        Path root=mc.gameDirectory.toPath();
        tour.pendingIo=CompletableFuture.supplyAsync(()->{
            try{return QaPhotoStore.open(root);}catch(IOException e){throw new CompletionException(e);}
        },IO);
    }
    private void rememberPose(Minecraft mc){
        heldPosition=mc.player.position();heldYaw=mc.player.getYRot();heldPitch=mc.player.getXRot();heldDimension=mc.level.dimension();
    }
    private boolean holdingPose(Minecraft mc){
        return heldPosition!=null&&mc.level.dimension().equals(heldDimension)&&mc.player.position().distanceToSqr(heldPosition)<.0225&&
                Math.abs(Mth.wrapDegrees(mc.player.getYRot()-heldYaw))<.7F&&Math.abs(mc.player.getXRot()-heldPitch)<.7F;
    }
    private boolean atTarget(Minecraft mc){
        return view!=null&&mc.level.dimension().equals(destination())&&mc.player.position().distanceToSqr(view.x(),view.y(),view.z())<=.0225;
    }
    static void userInput(){
        // Ignore only the key/button completing the initial GUI click. Never send any automatic input.
        if(active!=null&&System.nanoTime()-active.started>250_000_000L)interrupt();
    }
    private boolean same(Minecraft mc){
        return mc.getConnection()==connection&&mc.player!=null&&mc.level!=null&&mc.player.getUUID().equals(actor);
    }
    private ResourceKey<Level> destination(){
        if(view==null)return null;
        return switch(view.zone()){case HUB->HubManager.HUB;case SANCTUARY->SanctuaryWorld.LEVEL;default->null;};
    }
    private boolean expectedTravel(Minecraft mc){
        return view!=null&&(phase==Phase.ACK||phase==Phase.RENDER)&&!Objects.equals(origin,destination())
                &&(mc.level==null||Objects.equals(mc.level.dimension(),origin)||Objects.equals(mc.level.dimension(),destination()));
    }
    private void stop(Minecraft mc,String why){
        if(!stop.isEmpty()||phase==Phase.FINISH)return;
        stop=why;
        if(phase==Phase.ACK&&!request.isEmpty()&&mc.getConnection()==connection){
            try{PacketDistributor.sendToServer(new TestNet.Request("__cancel",request));}
            catch(IllegalStateException ignored){/* server lease expires independently; never retry travel */}
        }
        request="";
        if(view!=null&&phase!=Phase.WRITE)results.putIfAbsent(view.id(),why);
        restore(mc);
    }
    private void restore(Minecraft mc){
        if(hiddenByUs){if(mc.options.hideGui)mc.options.hideGui=originalHidden;hiddenByUs=false;}
    }
    static void interrupt(){if(active!=null)active.stop(Minecraft.getInstance(),"cancelled");}
    static boolean receive(Minecraft mc,TestNet.View ack){
        var s=active;
        if(s==null||s.phase!=Phase.ACK||!s.stop.isEmpty()||mc.getConnection()!=s.connection
                ||!AdminRequestIdentity.matches(s.request,ack.requestId()))return false;
        if(!ack.allowed()||"denied".equals(ack.feedback())){s.request="";s.stop(mc,"denied");return true;}
        if(!s.view.id().equals(ack.point()))return true; // own nonce but wrong point: never authorize a frame
        switch(ack.feedback()){
            case "loading" -> {return true;}
            case "moved" -> {
                s.request="";s.phase=Phase.RENDER;s.due=System.nanoTime()+20*SECOND;s.readySince=0;s.frames=0;
            }
            case "unsafe","manual" -> {
                s.results.put(s.view.id(),ack.feedback());s.waitRetries=0;s.request="";s.phase=Phase.NEXT;
                s.nextAllowed=System.nanoTime()+SECOND;s.view=null;
            }
            case "wait" -> {
                // An exact, terminal WAIT proves the server did not move this actor. Only this
                // outcome may retry a trip; never retry missing, timed-out or ambiguous replies.
                s.request="";s.phase=Phase.NEXT;
                if(s.waitRetries<2){s.index--;s.waitRetries++;s.nextAllowed=System.nanoTime()+s.waitRetries*3*SECOND;}
                else{s.results.put(s.view.id(),"wait");s.waitRetries=0;s.nextAllowed=System.nanoTime()+3*SECOND;}
                s.view=null;
            }
            case "expired","busy","invalid","outside" -> {s.request="";s.stop(mc,ack.feedback());}
            default -> {s.request="";s.stop(mc,"unexpected_reply");}
        }
        return true;
    }
    private void next(Minecraft mc,long now){
        if(now<nextAllowed)return;
        if(index==locations.size()){stop(mc,"completed");return;}
        rememberPose(mc);view=locations.get(index++);origin=mc.level.dimension();originActor=mc.player;
        request=AdminRequestIdentity.create();phase=Phase.ACK;due=now+45*SECOND;
        try{PacketDistributor.sendToServer(new TestNet.Request(view.id(),request));}
        catch(IllegalStateException e){stop(mc,"connection_error");}
    }
    private void finish(Minecraft mc){
        restore(mc);phase=Phase.FINISH;ioDue=System.nanoTime()+IO_LIMIT;
        if(store==null){if(same(mc))say(mc,t("failed"));active=null;return;}
        Map<String,String> snapshot=Map.copyOf(results);String reason=stop;
        pendingIo=CompletableFuture.supplyAsync(()->{
            try{return store.finish(snapshot,reason);}
            catch(IOException e){throw new CompletionException(e);}
        },IO);
    }
    static void tick(){
        if(draining!=null&&draining.isDone())draining=null;
        if(active!=null)active.update(Minecraft.getInstance());
    }
    private void detachSlowDisk(Minecraft mc){
        restore(mc);
        if(same(mc))say(mc,t("slow_disk",store==null?"screenshots/mineflux":store.directory().toString()));
        if(phase==Phase.FINISH)draining=pendingIo;
        else{
            // Do not abandon an open native image, enqueue more frames, or wait on the game thread.
            var known=store;var snapshot=Map.copyOf(results);
            draining=pendingIo.handleAsync((v,err)->{
                QaPhotoStore target=known!=null?known:v instanceof QaPhotoStore created?created:null;
                if(target!=null)try{target.finish(snapshot,"io_timeout");}catch(IOException ignored){}
                return null;
            },IO);
        }
        active=null;
    }
    private void update(Minecraft mc){
        long now=System.nanoTime();
        if(stop.isEmpty()&&phase!=Phase.FINISH){
            boolean travel=expectedTravel(mc);
            if(now-started>RUN_LIMIT)stop(mc,"tour_timeout");
            if(mc.getConnection()!=connection)stop(mc,"disconnected");
            else if(!mc.isWindowActive()||mc.screen!=null&&!(travel&&mc.screen instanceof ReceivingLevelScreen))stop(mc,"cancelled");
            else if(!same(mc)&&!(travel&&(mc.player==null||mc.level==null)))stop(mc,"disconnected");
            else if(!mc.options.hideGui||!mc.options.getCameraType().isFirstPerson())stop(mc,"camera_changed");
            else if(mc.player!=null&&mc.level!=null&&mc.player!=lastActor&&!(travel&&mc.level.dimension().equals(destination())&&mc.player.getUUID().equals(actor)))stop(mc,"actor_changed");
            else if(same(mc)&&(phase==Phase.NEXT||phase==Phase.WRITE||phase==Phase.OPEN)&&!holdingPose(mc))stop(mc,"camera_changed");
            else if(same(mc)&&phase==Phase.ACK&&!atTarget(mc)&&!holdingPose(mc)&&!travel)stop(mc,"camera_changed");
            else if(mc.player!=null&&(!mc.player.isAlive()||mc.player.isRemoved()&&!travel))stop(mc,"actor_changed");
        }
        if(phase==Phase.OPEN||phase==Phase.WRITE||phase==Phase.FINISH){
            if(!pendingIo.isDone()){if(now>=ioDue)detachSlowDisk(mc);return;}
            try{
                Object value=pendingIo.join();
                if(phase==Phase.OPEN){store=(QaPhotoStore)value;phase=Phase.NEXT;}
                else if(phase==Phase.WRITE){
                    results.put(view.id(),"captured");waitRetries=0;phase=Phase.NEXT;nextAllowed=now+SECOND;view=null;
                }else{
                    if(same(mc)){
                        long n=results.values().stream().filter("captured"::equals).count();
                        say(mc,t("done",n,locations.size(),((Path)value).toString()));
                    }
                    active=null;return;
                }
            }catch(CompletionException e){
                if(phase==Phase.FINISH){if(same(mc))say(mc,t("folder",store.directory().toString()));active=null;return;}
                if(view!=null)results.put(view.id(),"io_error");
                phase=Phase.NEXT;stop(mc,"io_error");
            }
        }
        if(!stop.isEmpty()){finish(mc);return;}
        if(phase==Phase.ACK&&now>=due){stop(mc,"ack_timeout");return;}
        if(phase==Phase.RENDER&&now>=due){
            // An unsettled pose or an unexpected dimension is not proof of arrival.
            if(validPose(mc)){
                results.put(view.id(),"render_timeout");lastActor=mc.player;rememberPose(mc);
                view=null;phase=Phase.NEXT;waitRetries=0;nextAllowed=now+SECOND;
            }else stop(mc,"render_timeout");
            return;
        }
        if(phase==Phase.NEXT&&same(mc)&&mc.screen==null&&mc.getOverlay()==null)next(mc,now);
    }
    private boolean validPose(Minecraft mc){
        if(!same(mc)||!destination().equals(mc.level.dimension())||mc.screen!=null||mc.getOverlay()!=null
                ||!mc.isWindowActive()||!mc.options.hideGui||!mc.options.getCameraType().isFirstPerson())return false;
        if(origin.equals(destination())&&mc.player!=originActor)return false;
        Camera cam=mc.gameRenderer.getMainCamera();
        return cam.getEntity()==mc.player&&!cam.isDetached()&&mc.player.position().distanceToSqr(view.x(),view.y(),view.z())<=.0225
                &&Math.abs(Mth.wrapDegrees(cam.getYRot()-view.yaw()))<=.35F&&Math.abs(cam.getXRot()-view.pitch())<=.35F
                &&cam.getPosition().distanceToSqr(mc.player.getEyePosition())<=.0625;
    }
    private boolean readyToRender(Minecraft mc){
        if(!validPose(mc)||mc.levelRenderer.countRenderedSections()==0)return false;
        Camera cam=mc.gameRenderer.getMainCamera();
        Vec3 eye=cam.getPosition(),look=Vec3.directionFromRotation(cam.getXRot(),cam.getYRot());
        // Check real, compiled client meshes in the camera's cone, not only the server's landing chunk.
        Vec3 side=new Vec3(-look.z,0,look.x).normalize();
        for(double d:new double[]{0,8,20,36})for(int s:d==0?new int[]{0}:new int[]{-1,0,1}){
            BlockPos p=BlockPos.containing(eye.add(look.scale(d)).add(side.scale(s*d*.3)));
            if(!mc.level.hasChunkAt(p)||!mc.levelRenderer.isSectionCompiled(p))return false;
        }
        return true;
    }
    static void frame(){
        if(active!=null)active.onFrame(Minecraft.getInstance());
    }
    private void onFrame(Minecraft mc){
        if(phase!=Phase.RENDER||!stop.isEmpty())return;
        long now=System.nanoTime();if(now>=due)return;
        if(!readyToRender(mc)){frames=0;readySince=0;return;}
        if(frames++==0)readySince=now;
        if(frames<3||now-readySince<500_000_000L)return;
        var target=mc.getMainRenderTarget();
        if(target.width<=0||target.height<=0||(long)target.width*target.height>16_777_216L){stop(mc,"frame_size");return;}
        var id=view.id();
        try{
            var image=Screenshot.takeScreenshot(target); // GL readback only here on the client render thread
            lastActor=mc.player;rememberPose(mc);phase=Phase.WRITE;ioDue=now+IO_LIMIT;
            try{
                pendingIo=CompletableFuture.runAsync(()->{
                    try(image){store.save(id,image::writeToFile);}
                    catch(IOException e){throw new CompletionException(e);}
                },IO);
            }catch(RejectedExecutionException e){image.close();throw e;}
        }catch(RuntimeException ex){phase=Phase.RENDER;stop(mc,"capture_error");}
    }
}
