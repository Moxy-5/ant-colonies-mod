"""The film of the roots under our trees (docs/plans/tree-roots.md), from the pictures of tools/film/tree_roots_*.film.

    python tools/tree_roots_film.py <screenshots> <out.mp4>

Film the three scenes first and move each one's pictures into one folder, as for tools/driver_nest_film.py, which does the work.
"""
import driver_nest_film as film

film.PARTS = [
    ('tree_roots_wild', 'whole', 2.5, 'A wild tree in newly made savanna'),
    ('tree_roots_wild', 'cut', 3, 'The ground cut open beside it: the lighter marks are the rooted soil'),
    ('tree_roots_wild', r'd_\d+_\d+', 0, 'Dug by hand, block by block: thin roots come out'),
    ('tree_roots_wild', r'sway_\d+', 0, 'They hang from the soil above and sway a little'),
    ('tree_roots_hand', 'whole', 2.5, 'The same in red earth, under an umbrella thorn'),
    ('tree_roots_hand', r'd_\d+_\d+', 0, 'Dug by hand in red earth'),
    ('tree_roots_hand', r'(sway|near)_\d+', 0, 'From inside'),
    ('tree_roots_hand', r'h_\d+_\d+', 0, 'The soil over them is taken away: they go with it'),
    ('tree_roots_nest', r'dug_\d+_\d+', 0, "The driver ants' first room, dug piece by piece (hurried): the roots come out one by one"),
    ('tree_roots_nest', r'empty_\d+', 0, 'The first ants wait for their queen'),
    ('tree_roots_nest', r'hung_\d+', 0, 'She is home, and the first chains hang on those same roots'),
    ('tree_roots_nest', r'great_\d+', 0, "The roots as they were till now, in a grown nest's curtain"),
]
if __name__ == '__main__':
    film.main()
