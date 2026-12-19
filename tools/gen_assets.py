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
        "operator": ((40, 100, 70), (120, 240, 140), (25, 25, 30)),
        "progression": ((55, 35, 105), (100, 230, 255), (25, 20, 45))}
for name, colors in NPCS.items():
    skin(*colors).save(A / f"textures/entity/npc_{name}.png")

# chave: (pt_br, en_us)
T = {
 "entity.mineflux.hub_npc": ("Personagem do Nexus", "HUB NPC"),
 "block.mineflux.steel_floor": ("Piso de Aço", "Steel Floor"),
 "block.mineflux.steel_casing": ("Carcaça de Aço", "Steel Casing"),
 "block.mineflux.hazard_stripe": ("Faixa de Alerta", "Hazard Stripe"),
 "block.mineflux.flux_panel": ("Painel Flux", "Flux Panel"),
 "block.mineflux.flux_core": ("Núcleo Flux", "Flux Core"),
 "npc.mineflux.guide": ("Guia do Nexus", "HUB Guide"),
 "npc.mineflux.merchant": ("Comprador de Minérios", "Merchant"),
 "npc.mineflux.engineer": ("Mestra da Oficina", "Chief Engineer"),
 "npc.mineflux.curator": ("Mestre das Cartas", "Card Curator"),
 "npc.mineflux.operator": ("Encarregado das Minas", "Portal Operator"),
 "npc.mineflux.progression": ("Mentora de Talentos", "Flux Mentor"),
 "sector.mineflux.plaza": ("Praça do Núcleo", "Core Plaza"),
 "sector.mineflux.market": ("Mercado", "Market"),
 "sector.mineflux.workshop": ("Oficina", "Workshop"),
 "sector.mineflux.archive": ("Pavilhão das Cartas", "Card Archive"),
 "sector.mineflux.portals": ("Galeria de Portais", "Portal Gallery"),
 "menu.mineflux.leave": ("Sair do MineFlux", "Leave MineFlux"),
 "menu.mineflux.go_hub": ("Ir para o Nexus", "Go to HUB"),
 "menu.mineflux.info.curator": ("Sorteie cartas nos pedestais e monte seu baralho no Álbum.", "Visit the Curator to open your collection and build a deck."),
 "item.mineflux.service_pickaxe": ("Picareta de Serviço", "Service Pickaxe"),
 "mine.mineflux.iron": ("Mina de Ferro", "Iron Mine"),
 "mine.mineflux.iron.info": ("Fácil", "Easy"),
 "mine.mineflux.crystal": ("Mina de Cristal", "Crystal Mine"),
 "mine.mineflux.crystal.info": ("Média", "Medium"),
 "mine.mineflux.magma": ("Mina de Magma", "Magma Mine"),
 "mine.mineflux.magma.info": ("Difícil", "Hard"),
 "menu.mineflux.enter": ("Entrar", "Enter"),
 "menu.mineflux.unlock": ("Liberar $%s", "Unlock $%s"),
 "msg.mineflux.locked": ("Mina bloqueada: libere com o Encarregado por %s Moedas Flux", "Mine locked: unlock it with the Operator for %s fluxcoins"),
 "msg.mineflux.not_enough": ("Você precisa de %s Moedas Flux", "You need %s fluxcoins"),
 "msg.mineflux.inventory_full": ("Libere um espaço para a Picareta de Serviço", "Free one slot for the Service Pickaxe"),
 "msg.mineflux.regenerated": ("A mina foi regenerada", "The mine regenerated"),
 "msg.mineflux.reset_soon": ("A mina regenera em %s segundos", "The mine regenerates in %s seconds"),
 "msg.mineflux.knockout": ("Você desmaiou e foi resgatado", "You passed out and were rescued"),
 "hud.mineflux.reset": ("Reinicia em %s", "Resets in %s"),
 "msg.mineflux.sold": ("Venda concluída: +%s Moedas Flux", "Sold: +%s fluxcoins"),
 "msg.mineflux.nothing_to_sell": ("Nenhuma venda pendente nesta rodada", "No pending sale for this round"),
 "hud.mineflux.coins": ("Moedas Flux: %s", "Fluxcoins: %s"),
 "hud.mineflux.multiplier": ("Multiplicador: %sx", "Multiplier: %sx"),
 "hud.mineflux.mult_parts": ("Mina ×%s · Equip. ×%s · Cartas ×%s · Evolução ×%s · Sinergia ×%s", "Mine ×%s · Gear ×%s · Cards ×%s · Progression ×%s · Synergy ×%s"),
 "hud.mineflux.level": ("Nv. %s · XP %s/%s · Pontos %s", "Lv. %s · XP %s/%s · Points %s"),
 "hud.mineflux.synergy": ("Sinergia ativa: %s", "Active synergy: %s"),
 "hud.mineflux.pending": ("Recibo pendente: %s moedas", "Pending receipt: $%s [R]"),
 "card.mineflux.kind.venda": ("Venda · %s ×%s", "Sale · %s ×%s"),
 "card.mineflux.kind.coleta": ("Coleta · %s ×%s", "Gather · %s ×%s"),
 "card.mineflux.kind.corte": ("Corte · %s ×%s", "Cut · %s ×%s"),
 "card.mineflux.kind.suporte": ("Suporte · %s ×%s", "Support · %s ×%s"),
 "gui.mineflux.build.open": ("Conjuntos salvos", "Build presets"),
 "gui.mineflux.build.title": ("MINEFLUX · CONJUNTOS SALVOS", "MINEFLUX · BUILD PRESETS"),
 "gui.mineflux.build.subtitle": ("Salve um conjunto de ferramenta, módulos e cartas", "Save and apply tool + deck"),
 "gui.mineflux.build.slot": ("Conjunto %s · %s", "Build %s · %s"),
 "gui.mineflux.build.saved": ("Salva", "Saved"),
 "gui.mineflux.build.empty": ("Vazia", "Empty"),
 "gui.mineflux.build.save": ("Salvar atual", "Save current"),
 "gui.mineflux.build.apply": ("Aplicar", "Apply"),
 "gui.mineflux.build.delete": ("Apagar", "Delete"),
 "gui.mineflux.build.back": ("Voltar", "Back"),
 "gui.mineflux.build.empty.detail": ("Selecione um espaço e salve seu conjunto atual.", "Choose a slot and save your current tool and deck."),
 "gui.mineflux.build.tool": ("Ferramenta: %s", "Tool: %s"),
 "gui.mineflux.build.deck": ("Cartas no baralho: %s", "Cards in deck: %s"),
 "gui.mineflux.build.service": ("Picareta de Serviço", "Service Pickaxe"),
 "gui.mineflux.build.no_cards": ("Baralho vazio", "Empty deck"),
 "gui.mineflux.build.locked": ("Conjuntos só podem ser editados no Nexus, perto do Mestre das Cartas.", "Builds can only be edited in the HUB near the Curator."),
 "gui.mineflux.build.hint": ("Três espaços · presets não compram cartas nem ferramentas.", "Three slots · presets do not buy cards or tools."),
 "build.mineflux.saved": ("Conjunto %s salvo.", "Build %s saved."),
 "build.mineflux.applied": ("Conjunto %s equipado.", "Build %s applied."),
 "build.mineflux.deleted": ("Conjunto %s apagado.", "Build %s deleted."),
 "build.mineflux.locked": ("A ferramenta deste conjunto ainda não está liberada.", "The tool in this build is not unlocked yet."),
 "build.mineflux.invalid": ("Conjunto vazio ou incompatível com as cartas, os espaços ou os módulos atuais.", "Build is empty or incompatible with current cards/slots."),
 "build.mineflux.stale": ("Conjunto mudou; dados atualizados. Tente novamente.", "Build changed; data refreshed. Try again."),
 "key.categories.mineflux": ("MineFlux", "MineFlux"),
 "key.mineflux.hub": ("Ir para o HUB", "Go to HUB"),
 "key.mineflux.menu": ("Abrir menu MineFlux", "Open MineFlux menu"),
 "key.mineflux.round": ("Abrir mochila ou resultados", "Open mining bag or results"),
 "hud.mineflux.round": ("Rodada: %s", "Round: %s"),
 "hud.mineflux.dynamic.crystal.next": ("Ressonância: %s · %s s", "Resonance: %s · %s s"),
 "hud.mineflux.dynamic.crystal.warning": ("Ressonância chegando: %s · %s s", "Resonance starting: %s · %s s"),
 "hud.mineflux.dynamic.crystal.active": ("Ressonância ativa: %s · %s s", "Resonance active: %s · %s s"),
 "hud.mineflux.dynamic.magma.next": ("Próxima onda: %s · %s s", "Next heat wave: %s · %s s"),
 "hud.mineflux.dynamic.magma.warning": ("Calor em %s · %s s", "Heat in %s · %s s"),
 "hud.mineflux.dynamic.magma.active": ("Zona quente: %s · %s s", "Hot zone: %s · %s s"),
 "hud.mineflux.dynamic.zone.northwest": ("noroeste", "northwest"),
 "hud.mineflux.dynamic.zone.northeast": ("nordeste", "northeast"),
 "hud.mineflux.dynamic.zone.southwest": ("sudoeste", "southwest"),
 "hud.mineflux.dynamic.zone.southeast": ("sudeste", "southeast"),
 "hud.mineflux.dynamic.zone.unknown": ("desconhecido", "unknown"),
 "msg.mineflux.dynamic.crystal.warning": ("Cristal ressoará no setor %s em %s segundos.", "Crystal resonance in sector %s in %s seconds."),
 "msg.mineflux.dynamic.crystal.active": ("Ressonância ativa em %s por %s segundos.", "Resonance active in %s for %s seconds."),
 "msg.mineflux.dynamic.magma.warning": ("Calor previsto em %s em %s segundos; prepare outra rota.", "Heat expected in %s in %s seconds; prepare another route."),
 "msg.mineflux.dynamic.magma.active": ("Zona quente em %s por %s segundos; mude de setor.", "Hot zone in %s for %s seconds; move to another sector."),
 "msg.mineflux.bag_full": ("Mochila cheia. Encerre a rodada para vender.", "Bag full. End the round to sell."),
 "round.mineflux.title": ("Mineração", "Mining"),
 "round.mineflux.bag": ("Mochila de mineração", "Mining bag"),
 "round.mineflux.results": ("Resultados da rodada", "Round results"),
 "round.mineflux.finish": ("Encerrar e voltar ao Nexus", "Finish and return to HUB"),
 "round.mineflux.time": ("%s · tempo restante %s", "%s · time left %s"),
 "round.mineflux.duration": ("%s · duração %s", "%s · duration %s"),
 "round.mineflux.capacity": ("Mochila: %s/%s", "Bag: %s/%s"),
 "round.mineflux.profit": ("Lucro da venda: %s Moedas Flux", "Sale profit: %s fluxcoins"),
 "round.mineflux.multipliers": ("Mina %sx · Equip. %sx · Cartas %sx · Evolução %sx · Sinergia %sx", "Mine %sx · Gear %sx · Cards %sx · Progression %sx · Synergy %sx"),
 "round.mineflux.total_multiplier": ("Total ×%s", "Total ×%s"),
 "round.mineflux.breakdown": ("Base $%s × %sx = $%s", "Base $%s × %sx = $%s"),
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
 "workshop.mineflux.modules": ("Módulos", "Modules"),
 "workshop.mineflux.module.title": ("MÓDULOS · %s", "MODULES · %s"),
 "workshop.mineflux.module.subtitle": ("Nível da ferramenta: %s · receitas são permanentes", "Tool level: %s · blueprints are permanent"),
 "workshop.mineflux.module.option": ("%s · %s", "%s · %s"),
 "workshop.mineflux.module.equipped": ("Instalado", "Installed"),
 "workshop.mineflux.module.owned": ("Possuído · instalar", "Owned · install"),
 "workshop.mineflux.module.price": ("$%s", "$%s"),
 "workshop.mineflux.module.back": ("Voltar", "Back"),
 "workshop.mineflux.module.hint": ("Instalações afetam próximas rodadas; recibos abertos não mudam.", "Installations affect future rounds; open receipts are unchanged."),
 "workshop.mineflux.module.slot.head": ("CABEÇA · precisão ou alcance", "HEAD · precision or reach"),
 "workshop.mineflux.module.slot.core": ("NÚCLEO · cadência ou valor", "CORE · cadence or value"),
 "workshop.mineflux.module.slot.socket": ("ENCAIXE · prospecção ou recarga", "SOCKET · prospecting or cooldown"),
 "workshop.mineflux.module.purchased": ("Projeto de módulo adquirido.", "Module blueprint acquired."),
 "workshop.mineflux.module.installed": ("Módulo instalado nesta ferramenta.", "Module installed on this tool."),
 "workshop.mineflux.module.removed": ("Módulo removido desta ferramenta.", "Module removed from this tool."),
 "module.mineflux.focused_head.name": ("Lente de Precisão", "Focus Lens"),
 "module.mineflux.focused_head.desc": ("Aumenta em 10 pontos percentuais a chance de crítico.", "Adds 10 percentage points to critical chance."),
 "module.mineflux.wide_head.name": ("Cabeça de Varredura", "Wide-Bore Head"),
 "module.mineflux.wide_head.desc": ("Amplia em 1 o raio de área, até o limite de 3.", "Adds 1 area radius, up to the cap of 3."),
 "module.mineflux.overclock_core.name": ("Núcleo Overclock", "Overclock Core"),
 "module.mineflux.overclock_core.desc": ("Aumenta em 10% a velocidade de mineração.", "Increases mining speed by 10%."),
 "module.mineflux.value_core.name": ("Núcleo de Valor", "Value Core"),
 "module.mineflux.value_core.desc": ("Multiplica em 1,08× o fator de venda da ferramenta.", "Multiplies the tool sale factor by 1.08×."),
 "module.mineflux.prospector_socket.name": ("Encaixe de Prospecção", "Prospector Socket"),
 "module.mineflux.prospector_socket.desc": ("Acrescenta 5 pontos percentuais à chance de recurso raro.", "Adds 5 percentage points to rare-resource chance."),
 "module.mineflux.capacitor_socket.name": ("Encaixe de Recarga", "Capacitor Socket"),
 "module.mineflux.capacitor_socket.desc": ("Reduz em 10% a recarga dos poderes ativos.", "Reduces active-power cooldown by 10%."),
 "workshop.mineflux.overview": ("%s · nível %s/%s", "%s · level %s/%s"),
 "workshop.mineflux.comparison": ("Ativo: %s", "Active: %s"),
 "workshop.mineflux.speed_vs": ("Velocidade ×%s → ×%s", "Speed ×%s → ×%s"),
 "workshop.mineflux.payout_vs": ("Venda ×%s → ×%s", "Payout ×%s → ×%s"),
 "workshop.mineflux.preview": ("Nív. %s · Vel. ×%s · $ ×%s", "Lv. %s · Spd ×%s · $ ×%s"),
 "workshop.mineflux.bag": ("Sua mochila está no nível %s", "Your bag is level %s"),
 "workshop.mineflux.progression": ("Desbloqueia no nível %s", "Unlocks at level %s"),
 "round.mineflux.tool": ("%s · nível %s", "%s · level %s"),

}

PROGRESSION_TEXT = {
 "progression.mineflux.menu": ("Árvore e melhorias", "Skills and upgrades"),
 "progression.mineflux.title": ("Progressão avançada", "Advanced progression"),
 "progression.mineflux.tab.skills": ("Habilidades", "Skills"),
 "progression.mineflux.tab.upgrades": ("Melhorias", "Upgrades"),
 "progression.mineflux.tab.synergies": ("Sinergias", "Synergies"),
 "progression.mineflux.node_chip": ("%s  %s", "%s  %s"),
 "progression.mineflux.branch_progress": ("%s · %s/%s nós", "%s · %s/%s nodes"),
 "progression.mineflux.node_rank": ("Nível do nó: %s/1", "Node rank: %s/1"),
 "progression.mineflux.level": ("Nível %s · XP %s/%s · Pontos %s", "Level %s · XP %s/%s · Points %s"),
 "progression.mineflux.buy_skill": ("Aprender · %s pt", "Learn · %s pt"),
 "progression.mineflux.buy_upgrade": ("Melhorar · $%s", "Upgrade · $%s"),
 "progression.mineflux.reset": ("Redefinir habilidades · $%s", "Reset skills · $%s"),
 "progression.mineflux.node_meta": ("Nível requerido: %s · Custo: %s ponto(s)", "Required level: %s · Cost: %s point(s)"),
 "progression.mineflux.requires": ("Requer %s", "Requires %s"),
 "progression.mineflux.owned": ("Desbloqueada", "Unlocked"),
 "progression.mineflux.locked_level": ("Nível insuficiente", "Level too low"),
 "progression.mineflux.locked_path": ("Desbloqueie o nó anterior", "Unlock the previous node"),
 "progression.mineflux.points": ("Pontos disponíveis: %s", "Available points: %s"),
 "progression.mineflux.rank": ("Nível %s/%s", "Level %s/%s"),
 "progression.mineflux.preview": ("Bônus acumulado: %s → %s", "Total bonus: %s → %s"),
 "progression.mineflux.price": ("Próximo custo: $%s", "Next cost: $%s"),
 "progression.mineflux.max": ("Nível máximo", "Maximum level"),
 "progression.mineflux.active": ("SINERGIA ATIVA", "SYNERGY ACTIVE"),
 "progression.mineflux.inactive": ("Sinergia inativa", "Synergy inactive"),
 "progression.mineflux.synergy_requirements": ("Equipamento %s · Carta %s · %s nós do caminho", "Gear %s · Card %s · %s nodes in path"),
 "progression.mineflux.mine_locked": ("Requer nível %s", "Requires level %s"),
 "progression.mineflux.preview_level": ("Requer nível %s", "Requires level %s"),
 "msg.mineflux.locked_level": ("Desbloqueie esta mina ao alcançar o nível %s.", "Reach level %s to unlock this mine."),
 "msg.mineflux.level_up": ("Nível %s alcançado · recompensa: $%s", "Level %s reached · reward: $%s"),
 "progression.mineflux.path.speed": ("Extração", "Extraction"),
 "progression.mineflux.path.fortune": ("Utilidade", "Utility"),
 "progression.mineflux.path.destruction": ("Poder", "Power"),
 "progression.mineflux.path.economy": ("Economia", "Economy"),
 "progression.mineflux.path.technology": ("Tecnologia", "Technology"),
 "progression.mineflux.upgrade.bag_capacity.name": ("Mochila ampliada", "Expanded backpack"),
 "progression.mineflux.upgrade.bag_capacity.desc": ("Aumenta permanentemente a capacidade da mochila em cada nível.", "Permanently increases backpack capacity with each level."),
 "progression.mineflux.upgrade.round_duration.name": ("Turno prolongado", "Extended shift"),
 "progression.mineflux.upgrade.round_duration.desc": ("Acrescenta segundos a cada rodada de mineração.", "Adds seconds to every mining round."),
 "progression.mineflux.upgrade.mining_speed.name": ("Ferramentas calibradas", "Calibrated tools"),
 "progression.mineflux.upgrade.mining_speed.desc": ("Aumenta a velocidade de mineração de todos os equipamentos.", "Increases mining speed for all gear."),
 "progression.mineflux.upgrade.fortune.name": ("Rendimento superior", "Higher yield"),
 "progression.mineflux.upgrade.fortune.desc": ("Gera mais unidades dos minérios coletados.", "Produces more units from mined resources."),
 "progression.mineflux.upgrade.sale_multiplier.name": ("Contrato de venda", "Sale contract"),
 "progression.mineflux.upgrade.sale_multiplier.desc": ("Eleva permanentemente o valor de venda dos recursos.", "Permanently raises the sale value of resources."),
 "progression.mineflux.upgrade.rare_chance.name": ("Prospecção rara", "Rare prospecting"),
 "progression.mineflux.upgrade.rare_chance.desc": ("Aumenta a chance de encontrar esmeraldas ou diamantes bônus.", "Increases the chance to find bonus emeralds or diamonds."),
 "progression.mineflux.upgrade.card_slots.name": ("Espaço de deck", "Deck capacity"),
 "progression.mineflux.upgrade.card_slots.desc": ("Libera mais espaços compráveis para combinar cartas.", "Unlocks more purchasable slots for card combinations."),
 "progression.mineflux.upgrade.ability_cooldown.name": ("Resfriamento Flux", "Flux cooldown"),
 "progression.mineflux.upgrade.ability_cooldown.desc": ("Reduz a espera entre ativações de sinergias.", "Reduces the wait between synergy activations."),
 "synergy.mineflux.crystal_resonance.name": ("Ressonância Cristalina", "Crystalline Resonance"),
 "synergy.mineflux.crystal_resonance.desc": ("Aumenta a venda em 10%, melhora a prospecção rara e libera um recurso bônus ao ressoar.", "Raises sale value by 10%, boosts rare prospecting, and grants a bonus resource on resonance."),
 "synergy.mineflux.eruption.name": ("Erupção", "Eruption"),
 "synergy.mineflux.eruption.desc": ("Aumenta a venda em 15%, expande o impacto e gera um recurso bônus.", "Raises sale value by 15%, expands the impact, and grants a bonus resource."),
 "synergy.mineflux.hyperdrive.name": ("Hiperdrive", "Hyperdrive"),
 "synergy.mineflux.hyperdrive.desc": ("Acelera a mineração e estende a janela da rodada, além de elevar a venda em 8%.", "Speeds up mining and extends the round, while raising sale value by 8%."),
 "synergy.mineflux.abyssal_collapse.name": ("Colapso Abissal", "Abyssal Collapse"),
 "synergy.mineflux.abyssal_collapse.desc": ("Aumenta a venda em 12% e prolonga a reação em cadeia por seis minérios.", "Raises sale value by 12% and extends chain reactions by six ores."),
 "synergy.mineflux.dimensional_rift.name": ("Ruptura Dimensional", "Dimensional Rift"),
 "synergy.mineflux.dimensional_rift.desc": ("Aumenta a venda em 25%, melhora a prospecção e pode abrir uma coleta rara.", "Raises sale value by 25%, boosts prospecting, and can yield a rare resource."),
}
T.update(PROGRESSION_TEXT)

PATH_TITLES = {
 "speed": (("Arranque", "Ritmo", "Cadência", "Aceleração", "Propulsão", "Fluxo", "Hiperfluxo", "Velocidade Máxima"),
           ("Kickstart", "Rhythm", "Cadence", "Acceleration", "Propulsion", "Flow", "Hyperflow", "Maximum Speed")),
 "fortune": (("Prospecção", "Olho de Lince", "Veio Rico", "Achado", "Bônus Mineral", "Mão de Midas", "Sorte Cósmica", "Fortuna Viva"),
             ("Prospecting", "Keen Eye", "Rich Vein", "Discovery", "Mineral Bonus", "Midas Touch", "Cosmic Luck", "Living Fortune")),
 "destruction": (("Fratura", "Eco Sísmico", "Impacto", "Reação", "Demolição", "Ruptura", "Cataclismo", "Colapso"),
                 ("Fracture", "Seismic Echo", "Impact", "Reaction", "Demolition", "Rupture", "Cataclysm", "Collapse")),
 "economy": (("Avaliação", "Negociação", "Lapidação", "Comissão", "Contrato", "Mercado Flux", "Alta Temporada", "Valor Absoluto"),
             ("Appraisal", "Bargaining", "Refining", "Commission", "Contract", "Flux Market", "Bull Run", "Absolute Value")),
 "technology": (("Extensão", "Cronometria", "Circuito", "Slot Técnico", "Supercapacidade", "Tempo Dilatado", "Resfriamento", "Interface Quântica"),
                ("Extension", "Chronometry", "Circuit", "Tech Slot", "Overcapacity", "Time Dilation", "Cooling", "Quantum Interface")),
}
PATH_EFFECTS = {
 "speed": ("Velocidade de mineração +%s%%.", "Mining speed +%s%%."),
 "fortune": ("Quantidade média de recursos +%s%%.", "Average resource yield +%s%%."),
 "destruction": ("Alcance da mineração em área +%s%%.", "Area mining reach +%s%%.", "Alcance da reação em cadeia +%s%%.", "Chain reaction reach +%s%%."),
 "economy": ("Valor de venda dos recursos +%s%%.", "Resource sale value +%s%%."),
 "technology": ("Capacidade da mochila +%s recursos.", "Backpack capacity +%s resources.", "Duração da rodada +%s segundos.", "Round duration +%s seconds.", "Recarga de sinergias -%s%%.", "Synergy cooldown -%s%%.", "Espaço máximo de cartas +%s.", "Maximum card slots +%s."),
}
ROMAN = ("I", "II", "III", "IV", "V", "VI", "VII", "VIII")
for path, (names, names_en) in PATH_TITLES.items():
    for i in range(8):
        node_id = f"{path}_{i+1}"
        T[f"progression.mineflux.node.{node_id}.name"] = (f"{names[i]} {ROMAN[i]}", f"{names_en[i]} {ROMAN[i]}")
        if path == "destruction": effect = PATH_EFFECTS[path][(i % 2)*2:(i % 2)*2+2]
        elif path == "technology": effect = PATH_EFFECTS[path][(i % 4)*2:(i % 4)*2+2]
        else: effect = PATH_EFFECTS[path]
        amount = ((3,3,4,4,5,5,6,8) if path == "speed" else
                  (2.5,2.5,3,3.5,4,4.5,5,6) if path == "fortune" else
                  (5,8,5,10,8,12,10,15) if path == "destruction" else
                  (3,3,4,5,5,6,8,10) if path == "economy" else
                  (32,8,3,1,48,12,4,1))[i]
        T[f"progression.mineflux.node.{node_id}.desc"] = (effect[0] % amount, effect[1] % amount)
for i, lang in enumerate(("pt_br", "en_us")):
    path = A / f"lang/{lang}.json"
    translations = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}
    translations.update({k: v[i] for k, v in T.items()})
    dump(path, translations)
print("assets ok")
