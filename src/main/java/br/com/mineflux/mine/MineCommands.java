package br.com.mineflux.mine;

import br.com.mineflux.core.*;
import br.com.mineflux.core.qa.AdminPolicy.Op;
import br.com.mineflux.net.ProgressionService;
import br.com.mineflux.player.Profile;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;
import static net.minecraft.commands.Commands.*;

final class MineCommands {
    enum Result { STATUS, DONE, ACTIVE, UNCHANGED, DENIED, INVALID }
    static void register(RegisterCommandsEvent event){
        // The solo owner may open a non-mutating QA menu even with cheats disabled.
        // Each preexisting administrative subcommand remains OP-only, including aliases.
        var root=literal("mf").requires(MineCommands::mayOpen);
        root.executes(c->{
            var s=c.getSource();
            if(s.getEntity() instanceof ServerPlayer p && br.com.mineflux.qa.TestService.allowed(p))
                br.com.mineflux.qa.TestService.open(p);
            else s.sendSuccess(()->Component.translatable("admin.mineflux.help"),false);
            return 1;
        });
        root.then(target(literal("status"),Op.STATUS,null));
        root.then(target(literal("minas"),Op.MINES,null));
        root.then(number(Op.LEVEL));
        root.then(number(Op.XP));
        root.then(number(Op.COINS));
        root.then(number(Op.BAG));
        root.then(number(Op.GEMS));
        var gear=literal("ferramenta").requires(s->s.hasPermission(2));
        String[] names={"industrial","cristal","magma","broca","abissal","canhao"};
        for(var g:Gear.values())gear.then(literal(names[g.ordinal()]).then(
                target(argument("valor",integer(1,Gear.MAX_LEVEL)),Op.GEAR,g)));
        root.then(gear);
        var node=event.getDispatcher().register(root);
        event.getDispatcher().register(literal("mineflux").requires(MineCommands::mayOpen)
                .executes(node.getCommand()).redirect(node));
    }
    private static boolean mayOpen(CommandSourceStack s){
        return s.hasPermission(2)||s.getEntity() instanceof ServerPlayer p&&br.com.mineflux.qa.TestService.allowed(p);
    }
    private static ArgumentBuilder<CommandSourceStack,?> number(Op op){
        return literal(op.id).requires(s->s.hasPermission(2)).then(target(argument("valor",integer(1,op.maximum(MiningConfig.MAX_TIER))),op,null));
    }
    private static ArgumentBuilder<CommandSourceStack,?> target(ArgumentBuilder<CommandSourceStack,?> cmd,Op op,Gear gear){
        return cmd.requires(s->s.hasPermission(2)).executes(c->apply(c,c.getSource().getPlayerOrException(),op,gear))
                .then(argument("jogador",EntityArgument.player()).executes(c->apply(c,EntityArgument.getPlayer(c,"jogador"),op,gear)));
    }
    private static int apply(CommandContext<CommandSourceStack> ctx,ServerPlayer p,Op op,Gear gear){
        int value=op==Op.MINES||op==Op.STATUS?0:getInteger(ctx,"valor");
        var result=applyTyped(ctx.getSource(),p,op,gear,value);
        return result==Result.STATUS||result==Result.DONE?1:0;
    }
    /** The one authoritative executor for both written commands and confirmed panel actions. */
    static Result applyTyped(CommandSourceStack source,ServerPlayer p,Op op,Gear gear,int value){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return Result.DENIED;
        if(!source.hasPermission(2))return Result.DENIED;
        if(op==null||!op.valid(value,gear==null?-1:gear.ordinal(),MiningConfig.MAX_TIER))return Result.INVALID;
        var old=Profile.of(p);
        if(op==Op.STATUS){
            source.sendSuccess(()->Component.translatable("admin.mineflux.status",p.getName(),old.progression().level(),
                    old.progression().experience(),old.progression().skillPoints(),old.coins(),old.tier()),false);
            return Result.STATUS;
        }
        if(old.round().active()){
            source.sendFailure(Component.translatable("admin.mineflux.active"));return Result.ACTIVE;
        }
        int n=op==Op.MINES?MineLayout.Mine.values().length:value;
        var next=old;
        boolean gems=false;
        switch(op){
            case LEVEL,XP -> {
                long amount=op==Op.LEVEL?AdminProgress.missing(old.progression(),n):n;
                if(amount>0)next=ProgressionService.awardExperience(old,p,amount);
            }
            case COINS -> next=old.withCoins(Economy.saturatedAdd(old.coins(),n));
            case BAG -> {while(next.tier()<n)next=next.upgraded(0);}
            case GEAR -> next=old.withGear(AdminProgress.raise(old.gear(),gear,n),0);
            case MINES -> next=old.withUnlocked(old.unlocked()|((1<<n)-1));
            case GEMS -> gems=InfinityService.grantGems(p,n);
            default -> throw new IllegalStateException();
        }
        if(!gems && next.equals(old)){
            source.sendFailure(Component.translatable("admin.mineflux.unchanged"));return Result.UNCHANGED;
        }
        if(!gems)Profile.save(p,next);
        MineManager.show(p,false);
        String operation=op.id;
        var result=Component.translatable("admin.mineflux.done",p.getName(),operation+(gear==null?"":" "+gear.id),n);
        source.sendSuccess(()->result,true);
        if(source.getEntity()!=p)p.displayClientMessage(result,false);
        return Result.DONE;
    }
    private MineCommands(){}
}
