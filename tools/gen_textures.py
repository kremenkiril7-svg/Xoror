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
m = noisy(128, 128, (30, 24, 26), 14, 1)
random.seed(7)
px = m.load()
for _ in range(500):  # тёмные полосы шерсти
    x, y = random.randint(0, 127), random.randint(0, 120)
    for k in range(random.randint(2, 7)):
        px[x, min(127, y + k)] = (12, 9, 10, 255)
for _ in range(120):  # кровавые пятна
    px[random.randint(0, 127), random.randint(0, 127)] = (90, 10, 12, 255)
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
