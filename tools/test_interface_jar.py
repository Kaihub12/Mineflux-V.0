#!/usr/bin/env python3
"""Contrato do artefato: selecionar idioma só no cliente; nenhuma dependência externa."""
import io
import json
from pathlib import Path
import tomllib
import unittest
from zipfile import ZipFile

LANG = "assets/mineflux/lang/"
RESOURCE_ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
MIXIN = "mineflux.client.mixins.json"
ENTRY = "br.com.mineflux.mixin.client.ClientLanguageMixin"
SELECTOR = {"gui.mineflux.locale.pt_br", "gui.mineflux.locale.en_us"}


def validate(jar, expected=None):
    """Usado pelo gate do JAR final. Isto NÃO carrega uma sessão gráfica/servidor."""
    if expected is None:
        expected = {iso: json.loads((RESOURCE_ROOT / LANG / f"{iso}.json").read_text(encoding="utf-8"))
                    for iso in ("pt_br", "en_us")}
    names = jar.namelist()

    def read(path):
        if names.count(path) != 1:
            raise ValueError(f"Faltando ou duplicado no JAR: {path}")
        return jar.read(path)

    toml = tomllib.loads(read("META-INF/neoforge.mods.toml").decode("utf-8"))
    registered = [entry["config"] for entry in toml.get("mixins", [])]
    if registered.count(MIXIN) != 1:
        raise ValueError("Config do seletor de idioma não registrada uma única vez no NeoForge")
    # A classe que toca o cliente não pode constar numa lista comum/de servidor,
    # nem numa segunda config registrada que a referencie.
    client_usages = 0
    for filename in registered:
        config = json.loads(read(filename))
        for side in ("mixins", "server", "client"):
            for entry in config.get(side, []):
                if config["package"] + "." + entry != ENTRY:
                    continue
                if side != "client" or filename != MIXIN:
                    raise ValueError("Mixin de idioma do cliente registrado em lado/config indevidos")
                client_usages += 1
    if client_usages != 1:
        raise ValueError("Mixin de idioma não presente exatamente uma vez na lista client")
    if not read(ENTRY.replace(".", "/") + ".class").startswith(b'\xca\xfe\xba\xbe'):
        raise ValueError("Classe do seletor ausente/inválida")
    for iso, original in expected.items():
        catalog = json.loads(read(LANG + iso + ".json"))
        if catalog != original or not SELECTOR.issubset(catalog):
            raise ValueError(f"Catálogo {iso} diverge da origem ou não inclui o seletor de idioma")


class InterfaceJarTest(unittest.TestCase):
    def setUp(self):
        self.catalogs = {iso: {"gui.mineflux.locale.pt_br": "PT-BR", "gui.mineflux.locale.en_us": "EN",
                               "hud.mineflux.round": title} for iso, title in
                         (("pt_br", "Rodada"), ("en_us", "Round"))}
        self.members = {"META-INF/neoforge.mods.toml": '[[mixins]]\nconfig = "' + MIXIN + '"',
                        MIXIN: json.dumps({"package": "br.com.mineflux.mixin.client",
                                           "client": ["ClientLanguageMixin"]}),
                        ENTRY.replace(".", "/") + ".class": b'\xca\xfe\xba\xbe'}
        for iso, catalog in self.catalogs.items():
            self.members[LANG + iso + ".json"] = json.dumps(catalog)

    def run_gate(self):
        store = io.BytesIO()
        with ZipFile(store, "w") as archive:
            for path, data in self.members.items():
                archive.writestr(path, data)
        with ZipFile(store, "r") as archive:
            validate(archive, self.catalogs)

    def test_expected(self):
        self.run_gate()

    def test_wrong_side(self):
        for side in ("server", "mixins"):
            with self.subTest(side=side):
                self.members[MIXIN] = json.dumps({"package": "br.com.mineflux.mixin.client",
                                                  side: ["ClientLanguageMixin"]})
                with self.assertRaisesRegex(ValueError, "indevidos"):
                    self.run_gate()

    def test_unregistered(self):
        self.members["META-INF/neoforge.mods.toml"] = ""
        with self.assertRaisesRegex(ValueError, "registrada"):
            self.run_gate()

    def test_swapped(self):
        self.members[LANG + "en_us.json"] = self.members[LANG + "pt_br.json"]
        with self.assertRaisesRegex(ValueError, "en_us"):
            self.run_gate()

    def test_missing(self):
        for path in (LANG + "pt_br.json", ENTRY.replace(".", "/") + ".class", MIXIN):
            with self.subTest(path=path):
                held = self.members.pop(path)
                with self.assertRaisesRegex(ValueError, "Faltando"):
                    self.run_gate()
                self.members[path] = held


if __name__ == "__main__":
    unittest.main()
