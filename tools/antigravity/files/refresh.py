#!/usr/bin/env python3
"""Run this after you put something into INPUT:   python refresh.py

Hands approved pictures on to the steps that need them, moves steps between ACTIVE and INACTIVE, and lists what's where.
Never deletes anything.
"""
import glob, os, shutil

HERE = os.path.dirname(os.path.abspath(__file__))
P = lambda *a: os.path.join(HERE, *a)
PLACES = ("ACTIVE", os.path.join("INACTIVE", "waiting"), os.path.join("INACTIVE", "finished"))


def find(step):
    return next((P(x, step) for x in PLACES if os.path.isdir(P(x, step))), None)


def move(step, place):
    a = find(step); b = P(place, step)
    if not a or a == b: return
    os.makedirs(P(place), exist_ok=True)
    try: shutil.move(a, b); print(f"{step} -> {place}")
    except OSError as e: print(f"Couldn't move {step}: close it in Antigravity and run this again. ({e})")


def given(step, name):
    """A file from INPUT/<step>, also when a whole folder was dropped in."""
    return next(iter(sorted(glob.glob(P("INPUT", step, "**", name), recursive=True))), None)


def hand_on(files, steps):
    for s in steps:
        d = find(s)
        if d:
            for f in files: shutil.copy(f, os.path.join(d, "reference"))


if __name__ == "__main__":
    style = given("01-style-test", "approved-style.png")
    if style:
        hand_on([style], ["02-medicine-icons", "03-clothing-icons", "05-melee-weapon-icons"])
        move("01-style-test", PLACES[2])
        if find("02-medicine-icons") == P(PLACES[1], "02-medicine-icons"): move("02-medicine-icons", "ACTIVE")
    zombies = [given("06-regular-zombie-concepts", f"regular_{z}.png") for z in ("walker", "runner", "brute", "screamer")]
    if all(zombies):
        hand_on(zombies, ["07-regular-zombie-models"])
        move("06-regular-zombie-concepts", PLACES[2])
        if find("07-regular-zombie-models") == P(PLACES[1], "07-regular-zombie-models"): move("07-regular-zombie-models", "ACTIVE")
    for place in PLACES:
        print("\n" + place)
        for s in sorted(os.listdir(P(place))) if os.path.isdir(P(place)) else []:
            if os.path.isdir(P(place, s)):
                got = sum(x != "PUT-RESULTS-HERE.txt" for _, _, f in os.walk(P("INPUT", s)) for x in f)
                print(f"  {s}" + (f"   ({got} files in INPUT)" if got else ""))
