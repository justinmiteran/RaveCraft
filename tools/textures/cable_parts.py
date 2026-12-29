"""Parts of the linked speakers and their cables: horn drivers, large woofer, connectors, screen, sheath and its mold.
Imported by gen_textures.py. All original: the user picked each one from rounds of Pillow proposals; the chosen pixels
are kept here as one palette per item (darkest tone first) and a 16x16 grid, one letter per palette index, '.' for
transparent."""
from __future__ import annotations

from machine_parts import grid

# The copper of the connectors, the cable plugs and the sockets, darkest tone first
COPPER = [(94, 42, 27), (122, 56, 36), (150, 72, 46), (176, 90, 58), (200, 112, 75), (222, 137, 98), (243, 166, 126),
          (255, 198, 164)]

HORN_DRIVER = ([
    (14, 14, 17), (24, 24, 28), (31, 31, 36), (36, 36, 42), (38, 40, 46), (46, 46, 53), (56, 56, 64), (64, 67, 73),
    (122, 64, 36), (76, 76, 86), (91, 93, 100), (160, 84, 52), (188, 102, 68), (117, 120, 127), (214, 126, 86),
    (143, 147, 154), (170, 173, 181), (244, 170, 126)], [
    "..qqqqqqqpppph..",
    ".qqqqqpppppppnh.",
    "qqepqppppnpnnenh",
    "qqpqppppnppnnnnh",
    "qppcccccdddddnnh",
    "qpcbcbcccccddfnh",
    "qqcccbaroabcdgnh",
    "qpccccaomacdffkh",
    "ppcccbaolacdfgkh",
    "ppdcccaliacdfgkh",
    "ppdccdcdcdddfjkh",
    "pnpdddffffgggkkh",
    "pnnnnnnnnkkkkkkh",
    "hpennnnnknkkkehh",
    ".hnnnkknkkkkkhh.",
    "..hhhhhhhhhhhh..",
])


LARGE_WOOFER = ([
    (14, 14, 17), (24, 24, 28), (31, 31, 36), (36, 36, 42), (38, 40, 46), (84, 36, 24), (46, 46, 53), (56, 56, 64),
    (64, 67, 73), (122, 64, 36), (76, 76, 86), (91, 93, 100), (160, 84, 52), (96, 96, 108), (188, 102, 68),
    (117, 120, 127), (214, 126, 86), (143, 147, 154), (170, 173, 181), (244, 170, 126)], [
    "..sssssssrrrri..",
    ".sssssqqqqrrrpi.",
    "ssertttqqooopepi",
    "ssrttaaaaccomppi",
    "srttaaaabcccmmpi",
    "srtaaabbcccddmpi",
    "sttaabnnkhcddmji",
    "stqabcnkhddggjji",
    "rqqbbbkhgdddhjfi",
    "rqqbbchgdcgghjfi",
    "rrqbcdcddghghjli",
    "rpqoccgggghhffli",
    "rppmmdgghghfflli",
    "irepmmjjjjffleii",
    ".ipppljjjflllii.",
    "..iiiiiiiiiiii..",
])


LARGE_HORN_DRIVER = ([
    (14, 14, 17), (24, 24, 28), (31, 31, 36), (36, 36, 42), (38, 40, 46), (46, 46, 53), (64, 67, 73), (124, 62, 36),
    (122, 64, 36), (91, 93, 100), (160, 84, 52), (166, 88, 52), (117, 120, 127), (188, 102, 68), (143, 147, 154),
    (214, 126, 84), (214, 126, 86), (170, 173, 181), (244, 170, 126), (246, 172, 130)], [
    "..rrrrrrroooog..",
    ".rrrrrooooooomg.",
    "rreoroooomommemg",
    "rroroooomoommmmg",
    "rootttttpppppmmg",
    "rotbcbcccccddlmg",
    "rrtccbasqabcdlmg",
    "rotcccaqnacdfljg",
    "oopccbaqkacdfljg",
    "oopcccakiacdfhjg",
    "oopccdcdcdddfhjg",
    "omollllllhhhhjjg",
    "ommmmmmmmjjjjjjg",
    "goemmmmmjmjjjegg",
    ".gmmmjjmjjjjjgg.",
    "..gggggggggggg..",
])


MALE_CONNECTOR = ([
    (12, 12, 15), (19, 19, 23), (28, 28, 34), (38, 38, 45), (50, 50, 59), (66, 66, 77), (122, 56, 36), (150, 72, 46),
    (176, 90, 58), (118, 121, 128), (200, 112, 75), (143, 147, 154), (222, 137, 98), (243, 166, 126),
    (205, 208, 214)], [
    "..............l.",
    ".............loj",
    "............loj.",
    "........h..loj..",
    ".......hknloj...",
    "......hkghnj....",
    ".....hkmngkm....",
    ".....cmnnmiig...",
    "....bdfmkkgg....",
    "...cddedkig.....",
    "..cdeebcbg......",
    "..efccca........",
    "..cddaa.........",
    ".cebcb..........",
    "ceb.............",
    "eb..............",
])


FEMALE_CONNECTOR = ([
    (12, 12, 15), (19, 19, 23), (28, 28, 34), (38, 38, 45), (48, 50, 56), (50, 50, 59), (94, 42, 27), (66, 66, 77),
    (122, 56, 36), (70, 73, 79), (150, 72, 46), (88, 88, 101), (94, 97, 104), (176, 90, 58), (118, 121, 128),
    (200, 112, 75), (143, 147, 154), (222, 137, 98), (170, 173, 181), (243, 166, 126), (205, 208, 214),
    (232, 235, 240)], [
    "................",
    ".....hhhhhd.....",
    "....hhhhfhdd....",
    "...hhhusssfdd...",
    "..hhvvtrrrsoda..",
    ".hhlvttrrpnofaa.",
    ".hhvttaaaakkjda.",
    ".hhsttaaaakkmca.",
    ".hfurpaabbkimca.",
    ".hfsrpabbbkijca.",
    ".ddhqpnniiiecaa.",
    "..ddoonkigmjaa..",
    "...dddmmmedaa...",
    "....aacdccaa....",
    ".....aaaaaa.....",
    "................",
])


DISPLAY_SCREEN = ([
    (7, 7, 9), (14, 20, 26), (10, 36, 20), (20, 30, 38), (31, 31, 37), (30, 46, 56), (57, 105, 65), (70, 125, 78),
    (95, 95, 110), (30, 128, 150), (84, 145, 91), (151, 128, 72), (97, 165, 104), (110, 184, 116), (214, 126, 86),
    (60, 200, 220), (213, 197, 136), (234, 222, 158), (150, 236, 244)], [
    "................",
    "................",
    "nnnnnnnnnnnnnnnn",
    "nriiiiiiiiiiieqc",
    "nmibbbdbbbbbbakc",
    "nmibpppppppdbahc",
    "nnibbbbbbdbbbakc",
    "nmibjjjjjbbbbahc",
    "nmibbdbbbbbbdagc",
    "nmidoooosfffbahc",
    "nkibbbbbdbbbbagc",
    "nkeaaaaaaaaaaahc",
    "nkkkrkrkrgrggggc",
    "nqkklklklhlhghqc",
    "nccccccccccccccc",
    "................",
])


CABLE_SHEATH = ([
    (7, 7, 9), (14, 14, 18), (22, 22, 27), (31, 31, 37), (41, 41, 49), (53, 53, 63), (95, 95, 110), (140, 140, 156)], [
    "................",
    "..hhggff........",
    ".hhggefeee......",
    ".gaafdddded.....",
    ".gaafdccdedb....",
    "..fe...gfdcb....",
    ".......gedb.....",
    "......gfecb.....",
    ".....gfecc......",
    ".....fedc.......",
    "....gfdcagghhh..",
    "....feeeeefhaag.",
    ".....eeeedhgaaf.",
    "......ddcdcgafe.",
    "........ccbbfe..",
    "................",
])


SHEATH_MOLD = ([
    (53, 53, 53), (78, 78, 80), (122, 122, 124), (146, 146, 148), (176, 176, 178), (216, 216, 216), (250, 250, 250)], [
    "................",
    ".ggggggggggggga.",
    ".gefefeeeeeeeea.",
    ".gfefefeededeea.",
    ".gefaaeaadaaeea.",
    ".gfeabeabeabefa.",
    ".geeabeabeabefa.",
    ".gfeabeabeabefa.",
    ".gefabeabeabefa.",
    ".geeabfabeabeea.",
    ".gdeabeabfabefa.",
    ".gdfabfabfabfca.",
    ".gededdececdcca.",
    ".gdeeeeddcdcdca.",
    ".eaaaaaaaaaaaaa.",
    "................",
])


def _item(item):
    return lambda: grid(item)


ITEMS = {name: _item(item) for name, item in {
    "horn_driver": HORN_DRIVER, "large_woofer": LARGE_WOOFER, "large_horn_driver": LARGE_HORN_DRIVER,
    "male_connector": MALE_CONNECTOR, "female_connector": FEMALE_CONNECTOR, "display_screen": DISPLAY_SCREEN,
    "cable_sheath": CABLE_SHEATH,
    "sheath_mold": SHEATH_MOLD}.items()}
