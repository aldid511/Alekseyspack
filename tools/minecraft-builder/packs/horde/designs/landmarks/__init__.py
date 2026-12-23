"""Landmark designs. Each function returns a finished Kit; SITES holds how often and where each one generates."""
SITES = {}


def site(weight, size, title, biomes='open', deep=False):
    """size: 'small' (roadside) or 'large' (rare). biomes: a has_landmark_<biomes> tag."""
    def wrap(f):
        SITES[f.__name__] = dict(make=f, weight=weight, size=size, title=title, biomes=biomes, deep=deep)
        return f
    return wrap


from . import military, roadside, civic, industry, wild, services  # noqa: E402,F401  (they register themselves)
