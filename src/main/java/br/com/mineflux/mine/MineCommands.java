package br.com.mineflux.mine;

import br.com.mineflux.core.*;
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
    private enum Op { STATUS, LEVEL, XP, COINS, BAG, GEAR, MINES, GEMS }
    static void register(RegisterCommandsEvent event){
        var root=literal("mf").requires(s->s.hasPermission(2));
        root.executes(c->{c.getSource().sendSuccess(()->Component.translatable("admin.mineflux.help"),false);return 1;});
        root.then(target(literal("status"),Op.STATUS,null));
        root.then(target(literal("minas"),Op.MINES,null));
        root.then(number("nivel",100,Op.LEVEL));
        root.then(number("xp",1000000,Op.XP));
        root.then(number("moedas",100000000,Op.COINS));
        root.then(number("mochila",MiningConfig.MAX_TIER,Op.BAG));
        root.then(number("gemas",6,Op.GEMS));
        var gear=literal("ferramenta");
        String[] names={"industrial","cristal","magma","broca","abissal","canhao"};
        for(var g:Gear.values())gear.then(literal(names[g.ordinal()]).then(
                target(argument("valor",integer(1,Gear.MAX_LEVEL)),Op.GEAR,g)));
        root.then(gear);
        var node=event.getDispatcher().register(root);
        event.getDispatcher().register(literal("mineflux").requires(s->s.hasPermission(2))
                .executes(node.getCommand()).redirect(node));
    }
    private static ArgumentBuilder<CommandSourceStack,?> number(String key,int max,Op op){
        return literal(key).then(target(argument("valor",integer(1,max)),op,null));
    }
    private static ArgumentBuilder<CommandSourceStack,?> target(ArgumentBuilder<CommandSourceStack,?> cmd,Op op,Gear gear){
        return cmd.executes(c->apply(c,c.getSource().getPlayerOrException(),op,gear))
                .then(argument("jogador",EntityArgument.player()).executes(c->apply(c,EntityArgument.getPlayer(c,"jogador"),op,gear)));
    }
    private static int apply(CommandContext<CommandSourceStack> ctx,ServerPlayer p,Op op,Gear gear){
        var source=ctx.getSource();
        var old=Profile.of(p);
        if(op==Op.STATUS){
            source.sendSuccess(()->Component.translatable("admin.mineflux.status",p.getName(),old.progression().level(),
                    old.progression().experience(),old.progression().skillPoints(),old.coins(),old.tier()),false);
            return 1;
        }
        if(old.round().active()){
            source.sendFailure(Component.translatable("admin.mineflux.active"));return 0;
        }
        int n=op==Op.MINES?MineLayout.Mine.values().length:getInteger(ctx,"valor");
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
            source.sendFailure(Component.translatable("admin.mineflux.unchanged"));return 0;
        }
        if(!gems)Profile.save(p,next);
        MineManager.show(p,false);
        String operation=switch(op){
            case LEVEL -> "nivel"; case XP -> "xp"; case COINS -> "moedas"; case BAG -> "mochila";
            case GEAR -> "ferramenta"; case MINES -> "minas"; case GEMS -> "gemas"; default -> "status";
        };
        var result=Component.translatable("admin.mineflux.done",p.getName(),operation+(gear==null?"":" "+gear.id),n);
        source.sendSuccess(()->result,true);
        if(source.getEntity()!=p)p.displayClientMessage(result,false);
        return 1;
    }
    private MineCommands(){}
}
