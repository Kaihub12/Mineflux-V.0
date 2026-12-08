#!/usr/bin/env python3
"""Gera texturas, modelos, blockstates e idiomas do MineFlux. Requer Pillow."""
import json, random
from pathlib import Path
from PIL import Image, ImageDraw

A = Path(__file__).resolve().parent.parent / "src/main/resources/assets/mineflux"
random.seed(7)

def noisy(base, spread=8, size=(16, 16)):
    img = Image.new("RGBA", size)
    for x in range(size[0]):
        for y in range(size[1]):
            d = random.randint(-spread, spread)
            img.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in base) + (255,))
    return img

def steel_floor():
    img = noisy((62, 70, 82)); d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 15, 15], outline=(36, 42, 52))
    for y in range(3, 14, 5):
        for x in range(3, 14, 5):
            d.line([x - 1, y + 1, x + 1, y - 1], fill=(104, 116, 132))
    return img

def steel_casing():
    img = noisy((48, 54, 66)); d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 15, 15], outline=(24, 28, 36))
    d.rectangle([3, 3, 12, 12], outline=(86, 96, 112))
    for p in [(1, 1), (14, 1), (1, 14), (14, 14)]:
        d.point(p, fill=(150, 160, 175))
    return img

def hazard_stripe():
    img = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            c = (232, 178, 30) if (x + y) % 8 < 4 else (30, 30, 34)
            d = random.randint(-8, 8)
            img.putpixel((x, y), tuple(max(0, min(255, v + d)) for v in c) + (255,))
    return img

def flux_panel():
    img = noisy((30, 40, 54)); d = ImageDraw.Draw(img)
    d.rectangle([2, 2, 13, 13], fill=(20, 150, 180), outline=(10, 70, 90))
    d.rectangle([4, 4, 11, 11], fill=(90, 225, 240))
    d.rectangle([6, 6, 9, 9], fill=(220, 255, 255))
    return img

def flux_core():
    img = noisy((20, 110, 150), 25); d = ImageDraw.Draw(img)
    d.line([9, 0, 5, 7, 10, 8, 6, 15], fill=(210, 255, 255), width=2)
    d.line([0, 0, 0, 15], fill=(15, 40, 60)); d.line([15, 0, 15, 15], fill=(15, 40, 60))
    return img

def skin(coat, accent, hair):
    """Skin 64x64 no layout padrão de jogador (camada base)."""
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0)); d = ImageDraw.Draw(img)
    face, pants, boot = (198, 150, 115), (40, 46, 58), (22, 24, 30)
    def box(u, v, w, h, dp, color):
        d.rectangle([u + dp, v, u + dp + 2 * w - 1, v + dp - 1], fill=color)
        d.rectangle([u, v + dp, u + 2 * dp + 2 * w - 1, v + dp + h - 1], fill=color)
    box(0, 0, 8, 8, 8, face)
    d.rectangle([8, 0, 15, 7], fill=hair); d.rectangle([0, 8, 31, 9], fill=hair); d.rectangle([24, 8, 31, 14], fill=hair)
    d.rectangle([9, 11, 14, 12], fill=accent)          # visor
    d.line([10, 14, 13, 14], fill=(120, 80, 60))
    box(16, 16, 8, 12, 4, coat)
    d.rectangle([23, 20, 24, 29], fill=accent); d.rectangle([20, 30, 27, 31], fill=boot)
    for u, v in [(40, 16), (32, 48)]:
        box(u, v, 4, 12, 4, coat); d.rectangle([u, v + 12, u + 15, v + 13], fill=accent)
        d.rectangle([u, v + 14, u + 15, v + 15], fill=face)
    for u, v in [(0, 16), (16, 48)]:
        box(u, v, 4, 12, 4, pants); d.rectangle([u, v + 12, u + 15, v + 15], fill=boot)
    return img

def dump(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

BLOCKS = {"steel_floor": steel_floor, "steel_casing": steel_casing, "hazard_stripe": hazard_stripe,
          "flux_panel": flux_panel, "flux_core": flux_core}
for sub in ("textures/block", "textures/entity"):
    (A / sub).mkdir(parents=True, exist_ok=True)
for name, make in BLOCKS.items():
    make().save(A / f"textures/block/{name}.png")
    dump(A / f"blockstates/{name}.json", {"variants": {"": {"model": f"mineflux:block/{name}"}}})
    dump(A / f"models/block/{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"mineflux:block/{name}"}})
    dump(A / f"models/item/{name}.json", {"parent": f"mineflux:block/{name}"})

def pickaxe():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); d = ImageDraw.Draw(img)
    d.line([2, 14, 10, 6], fill=(30, 36, 48), width=3); d.line([2, 14, 10, 6], fill=(110, 120, 140))
    head = [(3, 3), (7, 1), (11, 3), (13, 5), (15, 9), (13, 13)]
    d.line(head, fill=(12, 80, 100), width=3); d.line(head, fill=(70, 220, 240))
    d.rectangle([10, 4, 12, 6], fill=(250, 190, 40))
    return img

(A / "textures/item").mkdir(parents=True, exist_ok=True)
pickaxe().save(A / "textures/item/service_pickaxe.png")
dump(A / "models/item/service_pickaxe.json", {"parent": "minecraft:item/handheld", "textures": {"layer0": "mineflux:item/service_pickaxe"}})

NPCS = {"guide": ((30, 90, 130), (60, 225, 240), (70, 45, 30)),
        "merchant": ((140, 100, 25), (250, 205, 60), (30, 25, 20)),
        "engineer": ((180, 85, 30), (240, 240, 240), (150, 150, 155)),
        "curator": ((80, 40, 120), (215, 120, 250), (215, 215, 230)),
        "operator": ((40, 100, 70), (120, 240, 140), (25, 25, 30))}
for name, colors in NPCS.items():
    skin(*colors).save(A / f"textures/entity/npc_{name}.png")

# chave: (pt_br, en_us)
T = {
 "entity.mineflux.hub_npc": ("NPC do HUB", "HUB NPC"),
 "block.mineflux.steel_floor": ("Piso de Aço", "Steel Floor"),
 "block.mineflux.steel_casing": ("Carcaça de Aço", "Steel Casing"),
 "block.mineflux.hazard_stripe": ("Faixa de Alerta", "Hazard Stripe"),
 "block.mineflux.flux_panel": ("Painel Flux", "Flux Panel"),
 "block.mineflux.flux_core": ("Núcleo Flux", "Flux Core"),
 "npc.mineflux.guide": ("Guia do HUB", "HUB Guide"),
 "npc.mineflux.merchant": ("Mercador", "Merchant"),
 "npc.mineflux.engineer": ("Engenheira-Chefe", "Chief Engineer"),
 "npc.mineflux.curator": ("Curador de Cartas", "Card Curator"),
 "npc.mineflux.operator": ("Operador de Portais", "Portal Operator"),
 "sector.mineflux.plaza": ("Praça do Núcleo", "Core Plaza"),
 "sector.mineflux.market": ("Mercado", "Market"),
 "sector.mineflux.workshop": ("Oficina", "Workshop"),
 "sector.mineflux.archive": ("Arquivo de Cartas", "Card Archive"),
 "sector.mineflux.portals": ("Galeria de Portais", "Portal Gallery"),
 "menu.mineflux.leave": ("Sair do MineFlux", "Leave MineFlux"),
 "menu.mineflux.go_hub": ("Ir para o HUB", "Go to HUB"),
 "menu.mineflux.info.curator": ("Abra sua coleção e monte o deck com o Curador.", "Visit the Curator to open your collection and build a deck."),
 "item.mineflux.service_pickaxe": ("Picareta de Serviço", "Service Pickaxe"),
 "mine.mineflux.iron": ("Mina de Ferro", "Iron Mine"),
 "mine.mineflux.iron.info": ("Fácil", "Easy"),
 "mine.mineflux.crystal": ("Mina de Cristal", "Crystal Mine"),
 "mine.mineflux.crystal.info": ("Média", "Medium"),
 "mine.mineflux.magma": ("Mina de Magma", "Magma Mine"),
 "mine.mineflux.magma.info": ("Difícil", "Hard"),
 "menu.mineflux.enter": ("Entrar", "Enter"),
 "menu.mineflux.unlock": ("Liberar $%s", "Unlock $%s"),
 "msg.mineflux.locked": ("Mina bloqueada: libere com o Operador por %s fluxcoins", "Mine locked: unlock it with the Operator for %s fluxcoins"),
 "msg.mineflux.not_enough": ("Você precisa de %s fluxcoins", "You need %s fluxcoins"),
 "msg.mineflux.inventory_full": ("Libere um espaço para a Picareta de Serviço", "Free one slot for the Service Pickaxe"),
 "msg.mineflux.regenerated": ("A mina foi regenerada", "The mine regenerated"),
 "msg.mineflux.reset_soon": ("A mina regenera em %s segundos", "The mine regenerates in %s seconds"),
 "msg.mineflux.knockout": ("Você desmaiou e foi resgatado", "You passed out and were rescued"),
 "hud.mineflux.reset": ("Reinicia em %s", "Resets in %s"),
 "msg.mineflux.sold": ("Venda concluída: +%s fluxcoins", "Sold: +%s fluxcoins"),
 "msg.mineflux.nothing_to_sell": ("Nenhuma venda pendente nesta rodada", "No pending sale for this round"),
 "hud.mineflux.coins": ("Fluxcoins: %s", "Fluxcoins: %s"),
 "hud.mineflux.multiplier": ("Multiplicador: %sx", "Multiplier: %sx"),
 "hud.mineflux.mult_parts": ("Mina ×%s · Equip. ×%s · Cartas ×%s", "Mine ×%s · Gear ×%s · Cards ×%s"),
 "hud.mineflux.pending": ("Recibo pendente: $%s [R]", "Pending receipt: $%s [R]"),
 "card.mineflux.kind.venda": ("Venda · %s ×%s", "Sale · %s ×%s"),
 "card.mineflux.kind.coleta": ("Coleta · %s ×%s", "Gather · %s ×%s"),
 "card.mineflux.kind.corte": ("Corte · %s ×%s", "Cut · %s ×%s"),
 "card.mineflux.kind.suporte": ("Suporte · %s ×%s", "Support · %s ×%s"),
 "key.categories.mineflux": ("MineFlux", "MineFlux"),
 "key.mineflux.hub": ("Ir para o HUB", "Go to HUB"),
 "key.mineflux.menu": ("Abrir menu MineFlux", "Open MineFlux menu"),
 "key.mineflux.round": ("Abrir mochila ou resultados", "Open mining bag or results"),
 "hud.mineflux.round": ("Rodada: %s", "Round: %s"),
 "msg.mineflux.bag_full": ("Mochila cheia. Encerre a rodada para vender.", "Bag full. End the round to sell."),
 "round.mineflux.title": ("Mineração", "Mining"),
 "round.mineflux.bag": ("Mochila de mineração", "Mining bag"),
 "round.mineflux.results": ("Resultados da rodada", "Round results"),
 "round.mineflux.finish": ("Encerrar e voltar ao HUB", "Finish and return to HUB"),
 "round.mineflux.time": ("%s · tempo restante %s", "%s · time left %s"),
 "round.mineflux.duration": ("%s · duração %s", "%s · duration %s"),
 "round.mineflux.capacity": ("Mochila: %s/%s", "Bag: %s/%s"),
 "round.mineflux.profit": ("Lucro da venda: %s fluxcoins", "Sale profit: %s fluxcoins"),
 "round.mineflux.multipliers": ("Mina %sx · Equip. %sx · Cartas %sx", "Mine %sx · Gear %sx · Cards %sx"),
 "round.mineflux.total_multiplier": ("Total ×%s", "Total ×%s"),
 "round.mineflux.breakdown": ("Base $%s × %sx", "Base $%s × %sx"),
 "round.mineflux.status_pending": ("Venda pendente", "Pending sale"),
 "round.mineflux.status_sold": ("Vendido", "Sold"),
 "round.mineflux.status_empty": ("Sem minérios", "No ores"),
 "round.mineflux.service_tool": ("Picareta de Serviço", "Service Pickaxe"),
 "round.mineflux.equipment": ("Nível %s · Cap. %s · Saldo $%s", "Level %s · Cap. %s · Balance $%s"),
 "round.mineflux.sell": ("Vender recursos", "Sell resources"),
 "round.mineflux.sold": ("Recursos vendidos", "Resources sold"),
 "round.mineflux.upgrade": ("Melhorar por $%s", "Upgrade for $%s"),
 "round.mineflux.max_tier": ("Nível máximo", "Maximum level"),
 "round.mineflux.replay": ("Repetir rodada", "Repeat round"),
 "round.mineflux.portals": ("Escolher mina", "Choose mine"),
 "round.mineflux.empty": ("Inicie uma rodada na Galeria de Portais.", "Start a round in the Portal Gallery."),
 "round.mineflux.price_list": ("Preços por unidade", "Prices per unit"),
 "round.mineflux.priced_item": ("%s · $%s/un.", "%s · $%s per unit"),
 "round.mineflux.priced_subtotal": ("%s · ×%s · $%s/un. = $%s", "%s · ×%s · $%s/ea = $%s"),

 "item.mineflux.industrial_pickaxe": ("Picareta Industrial", "Industrial Pickaxe"),
 "item.mineflux.crystalline_pickaxe": ("Picareta Cristalina", "Crystalline Pickaxe"),
 "item.mineflux.volcanic_pickaxe": ("Picareta Vulcânica", "Volcanic Pickaxe"),
 "item.mineflux.plasma_drill": ("Broca de Plasma", "Plasma Drill"),
 "item.mineflux.abyssal_extractor": ("Extrator Abissal", "Abyssal Extractor"),
 "item.mineflux.quantum_shredder": ("Fragmentador Quântico", "Quantum Shredder"),
 "gear.mineflux.rarity.common": ("Comum", "Common"),
 "gear.mineflux.rarity.rare": ("Rara", "Rare"),
 "gear.mineflux.rarity.epic": ("Épica", "Epic"),
 "gear.mineflux.rarity.legendary": ("Lendária", "Legendary"),
 "gear.mineflux.rarity.mythic": ("Mítica", "Mythic"),
 "gear.mineflux.rank": ("Nível %s de %s", "Level %s of %s"),
 "gear.mineflux.speed": ("Velocidade do equipamento: ×%s", "Tool mining speed: ×%s"),
 "gear.mineflux.payout": ("Multiplicador da venda: ×%s", "Sale multiplier: ×%s"),
 "gear.mineflux.price": ("Aquisição: $%s", "Purchase: $%s"),
 "gear.mineflux.requirement": ("Requer %s e mochila nível %s", "Requires %s and bag level %s"),
 "gear.mineflux.next_cost": ("Próxima evolução: $%s", "Next upgrade: $%s"),
 "gear.mineflux.industrial_pickaxe.ability": ("Corte industrial: velocidade ×%s.", "Industrial cutting: ×%s speed."),
 "gear.mineflux.crystalline_pickaxe.ability": ("Fortuna %s · %s%% de chance de +1 recurso.", "Fortune %s · %s%% chance for +1 resource."),
 "gear.mineflux.volcanic_pickaxe.ability": ("Impacto em plano de %s blocos por lado.", "Planar impact, %s blocks per side."),
 "gear.mineflux.plasma_drill.ability": ("Motor de plasma: velocidade ×%s.", "Plasma motor: ×%s speed."),
 "gear.mineflux.abyssal_extractor.ability": ("Encadeia até %s minérios iguais adjacentes.", "Chains up to %s adjacent matching ores."),
 "gear.mineflux.quantum_shredder.ability": ("%s%% de chance de dobrar o recurso.", "%s%% chance to double the resource."),
 "workshop.mineflux.title": ("Oficina", "Workshop"),
 "workshop.mineflux.balance": ("Saldo $%s", "Balance $%s"),
 "workshop.mineflux.industrial_pickaxe.short": ("Industrial", "Industrial"),
 "workshop.mineflux.crystalline_pickaxe.short": ("Cristalina", "Crystalline"),
 "workshop.mineflux.volcanic_pickaxe.short": ("Vulcânica", "Volcanic"),
 "workshop.mineflux.plasma_drill.short": ("Plasma", "Plasma"),
 "workshop.mineflux.abyssal_extractor.short": ("Abissal", "Abyssal"),
 "workshop.mineflux.quantum_shredder.short": ("Quântico", "Quantum"),
 "workshop.mineflux.buy": ("Comprar por $%s", "Buy for $%s"),
 "workshop.mineflux.equip": ("Equipar", "Equip"),
 "workshop.mineflux.evolve": ("Evoluir por $%s", "Upgrade for $%s"),
 "workshop.mineflux.max": ("Nível máximo", "Maximum level"),
 "workshop.mineflux.service": ("Picareta de Serviço", "Service Pickaxe"),
 "workshop.mineflux.overview": ("%s · nível %s/%s", "%s · level %s/%s"),
 "workshop.mineflux.comparison": ("Ativo: %s", "Active: %s"),
 "workshop.mineflux.speed_vs": ("Velocidade ×%s → ×%s", "Speed ×%s → ×%s"),
 "workshop.mineflux.payout_vs": ("Venda ×%s → ×%s", "Payout ×%s → ×%s"),
 "workshop.mineflux.preview": ("Nív. %s · Vel. ×%s · $ ×%s", "Lv. %s · Spd ×%s · $ ×%s"),
 "workshop.mineflux.bag": ("Sua mochila está no nível %s", "Your bag is level %s"),
 "round.mineflux.tool": ("%s · nível %s", "%s · level %s"),

}
for i, lang in enumerate(("pt_br", "en_us")):
    dump(A / f"lang/{lang}.json", {k: v[i] for k, v in T.items()})
print("assets ok")
