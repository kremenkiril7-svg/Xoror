# Генерирует текстуры мода. Запуск: python3 tools/gen_textures.py
import random
from PIL import Image

OUT = "src/main/resources/assets/horrormod/textures/"

def noisy(w, h, base, var, seed):
    random.seed(seed)
    img = Image.new("RGBA", (w, h))
    px = img.load()
    for y in range(h):
        for x in range(w):
            d = random.randint(-var, var)
            px[x, y] = tuple(max(0, min(255, c + d)) for c in base) + (255,)
    return img

def rect(img, x0, y0, x1, y1, color):
    px = img.load()
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            px[x, y] = color

# ---- Монстр 128x128 (голова uv(0,0), 10x10x10 -> лицо x10..19, y10..19)
m = noisy(128, 128, (24, 16, 18), 14, 1)
random.seed(7)
px = m.load()
for _ in range(500):  # тёмные полосы шерсти
    x, y = random.randint(0, 127), random.randint(0, 120)
    for k in range(random.randint(2, 7)):
        px[x, min(127, y + k)] = (12, 9, 10, 255)
for _ in range(420):  # кровавые пятна и вены
    px[random.randint(0, 127), random.randint(0, 127)] = (130, 8, 10, 255)
rect(m, 10, 10, 19, 19, (22, 16, 18, 255))          # лицо
rect(m, 11, 13, 13, 14, (255, 30, 20, 255))         # глаза
rect(m, 16, 13, 18, 14, (255, 30, 20, 255))
rect(m, 12, 17, 17, 18, (10, 0, 0, 255))            # пасть
for x in range(12, 18, 2):
    px[x, 17] = (235, 235, 220, 255)                # зубы
m.save(OUT + "entity/monster.png")

e = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
rect(e, 11, 13, 13, 14, (255, 40, 20, 255))
rect(e, 16, 13, 18, 14, (255, 40, 20, 255))
e.save(OUT + "entity/monster_eyes.png")

# ---- Статуэтка 64x64 (голова uv(0,0) 8x8x8 -> лицо x8..15, y8..15)
def statue(base, eye, crack, seed):
    s = noisy(64, 64, base, 10, seed)
    rect(s, 8, 8, 15, 15, tuple(max(0, c - 10) for c in base) + (255,))
    rect(s, 9, 11, 10, 12, eye)
    rect(s, 13, 11, 14, 12, eye)
    rect(s, 10, 14, 13, 14, (15, 15, 15, 255))
    p = s.load()
    random.seed(seed + 5)
    for _ in range(14):
        x, y = random.randint(0, 63), random.randint(0, 55)
        for k in range(random.randint(3, 8)):
            p[x, y + k] = crack
            x = max(0, min(63, x + random.choice((-1, 0, 1))))
    return s

statue((125, 125, 130), (10, 10, 10, 255), (70, 70, 75, 255), 3).save(OUT + "entity/statue.png")
statue((105, 70, 70), (255, 20, 10, 255), (30, 0, 0, 255), 4).save(OUT + "entity/statue_angry.png")

# ---- Иконка предмета 16x16
ic = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
g = (130, 130, 135, 255)
d = (70, 70, 75, 255)
rect(ic, 5, 1, 10, 5, g)       # голова
rect(ic, 6, 3, 6, 3, (10, 10, 10, 255))
rect(ic, 9, 3, 9, 3, (10, 10, 10, 255))
rect(ic, 4, 6, 11, 11, g)      # тело
rect(ic, 3, 6, 3, 10, d)
rect(ic, 12, 6, 12, 10, d)
rect(ic, 5, 12, 10, 14, d)     # ноги/постамент
ic.save(OUT + "item/statue.png")
print("textures ok")


# ---- Иконки новых предметов 16x16
def icon(name, drawer):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    drawer(im)
    im.save(OUT + "item/" + name + ".png")

DK = (40, 40, 45, 255); MD = (95, 95, 105, 255); LT = (170, 170, 180, 255)
WD = (120, 80, 40, 255); WD2 = (80, 50, 25, 255); RD = (170, 20, 20, 255)

def pistol(im):
    rect(im, 3, 4, 12, 6, MD); rect(im, 3, 4, 12, 4, LT)
    rect(im, 11, 4, 13, 5, DK); rect(im, 4, 7, 6, 12, WD); rect(im, 7, 7, 8, 8, DK)
def smg(im):
    rect(im, 2, 5, 13, 7, MD); rect(im, 2, 5, 13, 5, LT); rect(im, 13, 5, 14, 6, DK)
    rect(im, 5, 8, 6, 13, DK); rect(im, 8, 8, 9, 10, DK); rect(im, 1, 6, 2, 8, WD)
def ak(im):
    rect(im, 3, 6, 14, 7, MD); rect(im, 3, 6, 14, 6, LT); rect(im, 0, 6, 3, 9, WD)
    rect(im, 14, 5, 15, 6, DK); rect(im, 6, 8, 8, 14, WD2); rect(im, 10, 8, 11, 9, DK)
    for i in range(4): im.putpixel((7 + i, 8 + i // 2), DK)
def knife(im):
    for i in range(8): rect(im, 4 + i, 10 - i, 5 + i, 11 - i, LT if i % 2 == 0 else (200, 200, 210, 255))
    rect(im, 2, 11, 4, 13, WD); rect(im, 3, 10, 5, 10, DK)
def bat(im):
    for i in range(11): rect(im, 2 + i, 13 - i, 3 + i, 14 - i, WD if i < 6 else (150, 100, 55, 255))
    rect(im, 10, 3, 12, 5, (150, 100, 55, 255)); im.putpixel((9, 5), LT); im.putpixel((11, 7), LT)
def katana(im):
    for i in range(12): rect(im, 3 + i, 12 - i, 3 + i, 12 - i, (210, 215, 225, 255)); im.putpixel((4 + i, 12 - i), LT)
    rect(im, 1, 12, 3, 14, (30, 30, 30, 255)); rect(im, 3, 11, 4, 12, (200, 160, 40, 255))
def gingerbread(im):
    rect(im, 5, 2, 10, 5, (160, 100, 50, 255)); rect(im, 3, 6, 12, 9, (160, 100, 50, 255))
    rect(im, 4, 10, 6, 14, (160, 100, 50, 255)); rect(im, 9, 10, 11, 14, (160, 100, 50, 255))
    rect(im, 6, 3, 6, 3, (255, 255, 255, 255)); rect(im, 9, 3, 9, 3, (255, 255, 255, 255)); rect(im, 7, 7, 8, 7, RD)
def pie(im):
    rect(im, 2, 8, 13, 12, (200, 140, 70, 255)); rect(im, 3, 6, 12, 8, (225, 170, 95, 255))
    rect(im, 4, 5, 11, 5, (225, 170, 95, 255)); rect(im, 6, 6, 9, 6, (150, 80, 40, 255)); rect(im, 5, 9, 10, 9, (150, 90, 45, 255))
def candy(im):
    rect(im, 5, 5, 10, 10, (230, 60, 120, 255)); rect(im, 6, 6, 9, 9, (255, 140, 190, 255))
    rect(im, 2, 6, 4, 9, (255, 240, 240, 255)); rect(im, 11, 6, 13, 9, (255, 240, 240, 255))
def medkit(im):
    rect(im, 2, 4, 13, 12, (240, 240, 240, 255)); rect(im, 2, 4, 13, 4, (180, 180, 180, 255))
    rect(im, 7, 5, 8, 11, RD); rect(im, 5, 7, 10, 8, RD); rect(im, 6, 2, 9, 3, DK)
def music_box(im):
    rect(im, 2, 7, 13, 13, WD); rect(im, 2, 5, 13, 7, (150, 100, 55, 255)); rect(im, 3, 4, 12, 4, WD2)
    rect(im, 6, 9, 9, 10, (230, 200, 60, 255)); im.putpixel((4, 2), (255, 255, 255, 255)); im.putpixel((5, 1), (255, 255, 255, 255))

for n, f in [("pistol", pistol), ("smg", smg), ("ak", ak), ("knife", knife), ("bat", bat), ("katana", katana),
             ("gingerbread", gingerbread), ("pie", pie), ("candy", candy), ("medkit", medkit), ("music_box", music_box)]:
    icon(n, f)
print("icons ok")
