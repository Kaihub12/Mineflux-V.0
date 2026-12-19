#!/usr/bin/env python3
"""Compara os dois idiomas do MineFlux, inclusive argumentos de mensagens."""
import json
import re
from collections import Counter
from pathlib import Path

LANG = Path(__file__).resolve().parents[1] / "src/main/resources/assets/mineflux/lang"
FORMAT = re.compile(r"%%|%(?:(\d+)\$)?s")


def unique_pairs(pairs):
    values = {}
    for key, value in pairs:
        if key in values:
            raise ValueError(f"chave duplicada: {key}")
        if not isinstance(value, str) or not value.strip():
            raise ValueError(f"texto vazio ou inválido: {key}")
        values[key] = value
    return values


def arguments(text):
    # Traduções podem reordenar %s com posições explícitas. %% é literal.
    implicit = 1
    signature = Counter()
    for match in FORMAT.finditer(text):
        if match[0] == "%%":
            continue
        if match[1] is None:
            signature[implicit] += 1
            implicit += 1
        else:
            position = int(match[1])
            if position < 1:
                raise ValueError(f"posição inválida: {match[0]}")
            signature[position] += 1
    return signature


def main():
    locales = {}
    for name in ("pt_br", "en_us"):
        try:
            values = json.loads((LANG / f"{name}.json").read_text(encoding="utf-8"),
                                object_pairs_hook=unique_pairs)
            if not isinstance(values, dict):
                raise ValueError("o arquivo deve conter um objeto JSON")
            locales[name] = values
        except ValueError as error:
            raise SystemExit(f"{name}: {error}") from error
    pt, en = locales.values()
    if pt.keys() != en.keys():
        raise SystemExit(f"Faltam em PT: {sorted(en.keys() - pt.keys())}; "
                         f"faltam em EN: {sorted(pt.keys() - en.keys())}")
    for key in sorted(pt):
        try:
            if arguments(pt[key]) != arguments(en[key]):
                raise ValueError("argumentos de tradução não correspondem")
        except ValueError as error:
            raise SystemExit(f"{key}: {error}") from error
    print(f"OK: {len(pt)} pares PT/EN; chaves únicas e argumentos de tradução conferem")


if __name__ == "__main__":
    main()
