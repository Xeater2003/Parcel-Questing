#!/usr/bin/env python3
"""Converts the pack's old tasks.json and offers.json into the Parcels Questing files.

Writes quests.json, traders.json, endgame.json and offers.json (plan section 8).
Task UUIDs are kept. Running it again overwrites those four files.

    python3 tools/convert_tasks.py                 # pack data -> run/config/parcels_questing
    python3 tools/convert_tasks.py --out some/dir
"""
import argparse
import json
import re
import shutil
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
OLD_NAMESPACE = "delivery_questing_2:"
NEW_NAMESPACE = "parcels_questing:"
# The KubeJS "either disk" tag becomes a native "any of".
ANY_OF_TAGS = {
    "reincorporated:storage_disks_4k": ["refinedstorage:4k_storage_disk", "ae2:item_storage_cell_4k"],
}


def new_id(old):
    return NEW_NAMESPACE + old[len(OLD_NAMESPACE):] if old.startswith(OLD_NAMESPACE) else old


def stack(old):
    """An item or fluid entry, with the old component string renamed to "components"."""
    out = {}
    for key in ("item", "tag", "fluid"):
        if key in old:
            out[key] = new_id(old[key])
    out["amount"] = old.get("amount", 1)
    if "nbt" in old:
        out["components"] = old["nbt"].replace(OLD_NAMESPACE, NEW_NAMESPACE)
    unknown = set(old) - {"item", "tag", "fluid", "amount", "nbt"}
    if unknown:
        raise ValueError(f"unhandled fields {sorted(unknown)} in {old}")
    return out


def want(old):
    if old.get("tag") in ANY_OF_TAGS:
        return {"anyOf": [{"item": item} for item in ANY_OF_TAGS[old["tag"]]], "amount": old.get("amount", 1)}
    return stack(old)


def wants(task):
    return [want(entry) for entry in task.get("items", []) + task.get("fluids", [])]


def trader_key(task):
    return (task.get("contractorName", "").strip(), task.get("profession", "").strip(), task.get("skin", ""))


def build_traders(tasks):
    """One trader per unique name + profession + skin. Returns {key: trader}."""
    uses = {}
    for task in tasks:
        uses.setdefault(trader_key(task), []).append(task)
    traders, ids = {}, set()
    for key, used in uses.items():
        name, profession, skin = key
        base = re.sub(r"[^a-z0-9]+", "_", name.lower().replace("'", "")).strip("_") or "trader"
        trader_id, number = base, 2
        while trader_id in ids:
            trader_id, number = f"{base}_{number}", number + 1
        ids.add(trader_id)
        trader = {"id": trader_id, "name": name, "profession": profession, "skin": skin}
        # Hidden by default only if every one of their contracts says so.
        if all(task.get("hideBody") for task in used):
            trader["hideBody"] = True
        traders[key] = trader
    return traders


def payment(task):
    return {"xp": task.get("experience", 0), "money": task.get("money", 0), "wants": wants(task)}


def contract(task, trader):
    out = {
        "id": task["id"],
        "name": task["name"],
        "description": task.get("description", ""),
        "trader": trader["id"],
        "minLevel": task.get("minLevel", 0),
        "requires": task.get("dependencies", []),
        "challenge": task.get("forced", False),
        **payment(task),
        "rewards": [stack(reward) for reward in task.get("rewards", [])],
    }
    if "hideBody" in task and task["hideBody"] != trader.get("hideBody", False):
        out["hideBody"] = task["hideBody"]
    return out


def endgame_contract(task, trader):
    return {
        "id": task["id"],
        "trader": trader["id"],
        **payment(task),
        "base": task["base"],
        "offset": task["offset"],
        "multiplier": task["multiplier"],
    }


def offer(old):
    return {**old, "item": new_id(old["item"])}


def add_voices(source, out, contracts, traders):
    """Merges the quest editor's voice.json into the contracts and traders, and copies the sound files."""
    settings = source / "voice.json"
    data = json.loads(settings.read_text(encoding="utf-8")) if settings.exists() else {}
    for entry in contracts:
        if entry["id"] in data.get("contracts", {}):
            entry["voice"] = data["contracts"][entry["id"]]
    for trader in traders:
        if trader["name"] in data.get("traders", {}):
            trader["voice"] = data["traders"][trader["name"]]
    copied = 0
    target = out / "voices"
    if source.is_dir() and source.resolve() != target.resolve():
        for sound in source.rglob("*.ogg"):
            copy = target / sound.relative_to(source)
            copy.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(sound, copy)
            copied += 1
    print(f"voices: {len(data.get('contracts', {}))} contracts with settings, {copied} sound files copied")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--in", dest="source", type=Path,
                        default=REPO.parent / "Delivery-Reincorporated" / "config" / "delivery_questing_2")
    parser.add_argument("--out", type=Path, default=REPO / "run" / "config" / "parcels_questing")
    parser.add_argument("--voices", type=Path, help="default: parcels_questing/voices next to the old config folder")
    args = parser.parse_args()

    old = json.loads((args.source / "tasks.json").read_text(encoding="utf-8"))
    offers = json.loads((args.source / "offers.json").read_text(encoding="utf-8"))["offers"]
    traders = build_traders(old["tasks"] + old["endgameTasks"])
    files = {
        "quests.json": {"contracts": [contract(t, traders[trader_key(t)]) for t in old["tasks"]]},
        "traders.json": {"traders": list(traders.values())},
        "endgame.json": {"contracts": [endgame_contract(t, traders[trader_key(t)]) for t in old["endgameTasks"]]},
        "offers.json": {"offers": [offer(o) for o in offers]},
    }
    args.out.mkdir(parents=True, exist_ok=True)
    add_voices(args.voices or args.source.parent / "parcels_questing" / "voices", args.out,
               files["quests.json"]["contracts"], files["traders.json"]["traders"])
    for name, content in files.items():
        (args.out / name).write_text(json.dumps(content, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        print(f"{name}: {len(next(iter(content.values())))} entries")
    print(f"Written to {args.out}")


if __name__ == "__main__":
    main()
