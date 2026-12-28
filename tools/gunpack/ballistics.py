"""How a real bullet slows and drops, and the TaCZ bullet numbers that come closest to it. 1 block = 1 m.

Real bullet: standard drag tables (G1 flat-base, G7 boat-tail, GS smooth sphere) with the cartridge's ballistic
coefficient, in sea-level air at 15 C.
TaCZ bullet (read from EntityKineticBullet in 1.2.0-hotfix2), each tick: move by v, then v *= 1 - friction, then
v.y -= gravity (blocks per tick squared). It starts at speed * GlobalBulletSpeedModifier / 20 blocks per tick; that
server setting is 2 by default, so the speed in the gun file is half the real muzzle speed.
"""
import bisect

AIR = 1.225            # kg/m3
SOUND = 340.3          # m/s
G = 9.80665
LB_IN2 = 703.07        # kg/m2 in 1 lb/in2, the unit of a ballistic coefficient
TICK = 0.05
SPEED_SETTING = 2.0    # GlobalBulletSpeedModifier in tacz-server.toml, TaCZ's default
FIT_BLOCKS = range(20, 201, 20)

# (Mach, drag coefficient). The standard tables, thinned; between points it is a straight line.
DRAG = {
    "G1": [(0, .2629), (.3, .2214), (.5, .2032), (.6, .2034), (.7, .2165), (.75, .2313), (.8, .2546), (.85, .2901),
           (.9, .3415), (.95, .4084), (1, .4805), (1.05, .5427), (1.1, .5883), (1.15, .6191), (1.2, .6393),
           (1.3, .6589), (1.4, .6625), (1.5, .6573), (1.6, .6474), (1.8, .6210), (2, .5934), (2.2, .5685),
           (2.4, .5481), (2.6, .5325), (2.8, .5211), (3, .5133), (3.5, .5040)],
    "G7": [(0, .1198), (.5, .1194), (.7, .1202), (.8, .1242), (.85, .1306), (.9, .1464), (.925, .1660), (.95, .2054),
           (.975, .2993), (1, .3803), (1.025, .4015), (1.05, .4043), (1.1, .4014), (1.2, .3884), (1.3,
           .3732), (1.4, .3580), (1.6, .3315), (1.8, .3117), (2, .2980), (2.2, .2864), (2.4, .2752), (2.6,
           .2643), (2.8, .2533), (3, .2424), (3.5, .2154)],
    "GS": [(0, .4662), (.3, .4827), (.5, .4970), (.6, .5260), (.7, .5920), (.8, .6610), (.9, .7370), (1, .8140),
           (1.1, .8870), (1.2, .9510), (1.3, .9910), (1.4, 1.003), (1.6, 1.009), (2, 1.001), (2.5, .9810), (3, .9610)],
}


def drag_coefficient(model, mach):
    table = DRAG[model]
    i = min(max(bisect.bisect(table, (mach,)), 1), len(table) - 1)
    (m0, c0), (m1, c1) = table[i - 1], table[i]
    return c0 + (c1 - c0) * (mach - m0) / (m1 - m0)


def real_flight(muzzle, model, bc, blocks):
    """[(speed m/s, drop m)] of a bullet fired level, at every whole block from 0 to blocks."""
    k = AIR * 3.14159265 / 8 / (bc * LB_IN2)
    vx, vy, y, out, step = muzzle, 0.0, 0.0, [(muzzle, 0.0)], 0.1
    for _ in range(blocks):
        for _ in range(int(1 / step)):
            v = (vx * vx + vy * vy) ** 0.5
            dt = step / vx
            a = k * drag_coefficient(model, v / SOUND) * v
            y += vy * dt - G * dt * dt / 2
            vx, vy = vx - a * vx * dt, vy - a * vy * dt - G * dt
        out.append(((vx * vx + vy * vy) ** 0.5, -y))
    return out


def tacz_flight(muzzle, friction, gravity, blocks):
    """The same for TaCZ's bullet. It flies straight within a tick."""
    vx, vy, x, y, out = muzzle * TICK, 0.0, 0.0, 0.0, []
    while len(out) <= blocks:
        while len(out) <= blocks and len(out) <= x + vx:
            out.append(((vx * vx + vy * vy) ** 0.5 / TICK, -(y + vy * (len(out) - x) / vx)))
        x, y = x + vx, y + vy
        vx, vy = vx * (1 - friction), vy * (1 - friction) - gravity
    return out


def fit(muzzle, model, bc):
    """(friction, gravity) that bring TaCZ's bullet closest to the real one over FIT_BLOCKS."""
    real = real_flight(muzzle, model, bc, FIT_BLOCKS[-1])
    # TaCZ loses about friction * 20 m/s per block, whatever the speed. Its speed is a staircase, one step per tick:
    # compare the middle of the step, not its edge.
    friction = sum((muzzle - real[d][0]) * d for d in FIT_BLOCKS) / sum(d * d for d in FIT_BLOCKS) * TICK
    unit = tacz_flight(muzzle, friction, 1.0, FIT_BLOCKS[-1])       # drop is proportional to gravity
    gravity = sum(real[d][1] / d * unit[d][1] / d for d in FIT_BLOCKS) / sum((unit[d][1] / d) ** 2 for d in FIT_BLOCKS)
    return round(friction, 4), round(gravity, 4)


def test():
    """Against speeds printed in the SIG Sauer ballistics data 2024 (feet per second, yards)."""
    for muzzle, bc, yards, printed in ((1165, .165, (25, 50, 100), (1111, 1065, 993)),       # 9mm 124 gr
                                       (830, .205, (25, 50, 100), (816, 803, 777)),          # .45 230 gr
                                       (2900, .398, (100, 200, 300), (2667, 2447, 2236))):   # .308 150 gr
        flight = real_flight(muzzle * .3048, "G1", bc, 300)
        for y, want in zip(yards, printed):
            got = flight[round(y * .9144)][0] / .3048
            assert abs(got / want - 1) < .01, (muzzle, y, got, want)
    print("ballistics.py: ok")


if __name__ == "__main__":
    test()
