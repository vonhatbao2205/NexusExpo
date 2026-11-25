"""Check the shipped Vietnamese string keys and Android format arguments against English."""

from collections import Counter
from pathlib import Path
import re
import xml.etree.ElementTree as ET

RES = Path(__file__).resolve().parents[1] / "main" / "res"
FORMAT = re.compile(r"%(?:\d+\$)?[-#+ 0,(<]*\d*(?:\.\d+)?[tT]?[a-zA-Z%]")


def read_strings(directory):
    strings = {}
    for element in ET.parse(RES / directory / "strings.xml").findall("string"):
        key = element.attrib["name"]
        if key in strings:
            raise SystemExit(f"{directory}: duplicate string {key}")
        strings[key] = "".join(element.itertext())
    return strings


def main():
    english = read_strings("values")
    vietnamese = read_strings("values-vi")
    errors = []
    for key in sorted(english.keys() | vietnamese.keys()):
        if key not in vietnamese:
            errors.append(f"{key}: missing translation")
        elif key not in english:
            errors.append(f"{key}: missing English source")
        elif not vietnamese[key].strip():
            errors.append(f"{key}: empty translation")
        elif Counter(FORMAT.findall(english[key])) != Counter(FORMAT.findall(vietnamese[key])):
            errors.append(f"{key}: format arguments differ")
    if errors:
        raise SystemExit("\n".join(errors))
    print(f"{len(english)} Vietnamese strings verified. All keys and placeholders match.")


if __name__ == "__main__":
    main()
