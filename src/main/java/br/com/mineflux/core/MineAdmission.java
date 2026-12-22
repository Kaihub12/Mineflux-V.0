package br.com.mineflux.core;

import br.com.mineflux.core.MineLayout.Mine;

/** Ordem dos impedimentos da entrada, sem comprar a liberação nem tocar no perfil. */
public final class MineAdmission {
    public enum Block { READY, ROUND_ACTIVE, RECEIPT_PENDING, LEVEL, MISSING_COINS, MINE_CLOSED, INVENTORY }

    public static Block entrance(MineAccessPlan.Entry access, boolean hasFreeInventorySlot) {
        if (access.status() == MineAccessPlan.Status.PENDING_SALE) return Block.RECEIPT_PENDING;
        if (access.activeRound()) return Block.ROUND_ACTIVE;
        if (access.levelsMissing() > 0) return Block.LEVEL;
        if (!access.unlocked()) return access.coinsMissing() > 0 ? Block.MISSING_COINS : Block.MINE_CLOSED;
        return hasFreeInventorySlot ? Block.READY : Block.INVENTORY;
    }

    /** Uma notificação por mina e impedimento durante o contato com a faixa. */
    public static final class PortalContact {
        private Mine mine;
        private Block last;
        private Mine duo;
        private int reminder=-1;
        // Mantém a opção até sair da faixa, inclusive se a pessoa soltar a tecla.
        public boolean duo(Mine current,boolean crouching){
            if(duo!=current){duo=null;reminder=-1;}
            if(crouching)duo=current;
            return duo!=null;
        }
        public boolean remind(int tick){
            if(tick<reminder)return false;
            reminder=tick+50;
            return true;
        }

        public boolean notice(Mine target, Block block) {
            if (block == Block.READY) {
                mine = null;
                last = null;
                return false;
            }
            if (mine == target && last == block) return false;
            mine = target;
            last = block;
            return true;
        }
    }

    private MineAdmission() {}
}
