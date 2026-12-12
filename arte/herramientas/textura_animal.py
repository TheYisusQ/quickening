"""Cambios de textura de los animales animados (vaca, oveja y cerdo; adultos y crias), sin
dependencias (solo la biblioteca estandar).

Son los mismos que hace el mod en tiempo de ejecucion (AnimalTextureEdit.java, con los mismos
datos en ESPECIES); si se cambia uno, hay que cambiar el otro (las pruebas del mod lo comprueban).
Coordenadas en pixeles de la textura de referencia (64 de ancho; 32 en la cria de cerdo). La
salida mide siempre 64x64 en esas unidades: lo que falta se rellena de transparente, y la zona
libre de abajo, (0,40) en adelante, lleva las orejas, el parpado y la pupila.

Uso como programa:
    python arte/herramientas/textura_animal.py <tipo> <entrada.png> <salida.png>
con <tipo> una clave de ESPECIES (vaca, vaca_cria, oveja, oveja_cria, oveja_lana, oveja_lana_cria,
oveja_sublana, cerdo, cerdo_cria).
"""
import struct
import sys
import zlib

BLANCO = (255, 255, 255, 255)
NEGRO = (0, 0, 0, 255)
# Interior de la boca (como AnimalTextureEdit): lengua en dos tonos y fondo
LENGUA = (0xB4, 0x60, 0x6A, 255)
LENGUA_OSCURA = (0xA0, 0x54, 0x60, 255)
BOCA = (0x3E, 0x1C, 0x22, 255)


# --- PNG minimo -----------------------------------------------------------------------------------

def leer_png(datos):
    """Devuelve (ancho, alto, pixeles) con pixeles[y][x] = (r, g, b, a)."""
    assert datos[:8] == b'\x89PNG\r\n\x1a\n', 'no es un PNG'
    pos, idat, paleta, trns = 8, b'', [], b''
    while pos < len(datos):
        n, tipo = struct.unpack('>I4s', datos[pos:pos + 8])
        cuerpo = datos[pos + 8:pos + 8 + n]
        pos += 12 + n
        if tipo == b'IHDR':
            ancho, alto, prof, color, _, _, entrelazado = struct.unpack('>IIBBBBB', cuerpo)
            assert entrelazado == 0, 'PNG entrelazado no soportado'
        elif tipo == b'PLTE':
            paleta = [tuple(cuerpo[i:i + 3]) for i in range(0, n, 3)]
        elif tipo == b'tRNS':
            trns = cuerpo
        elif tipo == b'IDAT':
            idat += cuerpo
    crudo = zlib.decompress(idat)
    canales = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[color]
    bpp = max(1, canales * prof // 8)
    fila_bytes = (ancho * canales * prof + 7) // 8
    filas, previa, i = [], bytearray(fila_bytes), 0
    for _ in range(alto):
        filtro = crudo[i]
        fila = bytearray(crudo[i + 1:i + 1 + fila_bytes])
        i += 1 + fila_bytes
        for k in range(fila_bytes):
            a = fila[k - bpp] if k >= bpp else 0
            b = previa[k]
            c = previa[k - bpp] if k >= bpp else 0
            if filtro == 1:
                fila[k] = (fila[k] + a) & 255
            elif filtro == 2:
                fila[k] = (fila[k] + b) & 255
            elif filtro == 3:
                fila[k] = (fila[k] + (a + b) // 2) & 255
            elif filtro == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                fila[k] = (fila[k] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        filas.append(fila)
        previa = fila
    pix = []
    for fila in filas:
        linea = []
        for x in range(ancho):
            if prof < 8:
                bit = x * prof
                v = (fila[bit // 8] >> (8 - prof - bit % 8)) & ((1 << prof) - 1)
                muestras = [v]
            else:
                muestras = list(fila[x * canales:(x + 1) * canales])
            if color == 3:
                r, g, b = paleta[muestras[0]]
                a = trns[muestras[0]] if muestras[0] < len(trns) else 255
            elif color == 6:
                r, g, b, a = muestras
            elif color == 2:
                r, g, b = muestras
                a = 255
            elif color == 4:
                r = g = b = muestras[0]
                a = muestras[1]
            else:
                r = g = b = muestras[0]
                a = 255
            linea.append((r, g, b, a))
        pix.append(linea)
    return ancho, alto, pix


def escribir_png(ancho, alto, pix):
    crudo = b''.join(b'\x00' + bytes(v for p in fila for v in p) for fila in pix)

    def trozo(tipo, cuerpo):
        return struct.pack('>I', len(cuerpo)) + tipo + cuerpo + struct.pack('>I', zlib.crc32(tipo + cuerpo))

    return (b'\x89PNG\r\n\x1a\n' + trozo(b'IHDR', struct.pack('>IIBBBBB', ancho, alto, 8, 6, 0, 0, 0))
            + trozo(b'IDAT', zlib.compress(crudo, 9)) + trozo(b'IEND', b''))


# --- Datos por tipo ----------------------------------------------------------------------------------
# blancos: pixeles del ojo que pasan a blanco.
# pintadas: orejas pintadas en la cabeza -> pelo: (x, y, ancho, alto, fx, fy, fh): cada pixel (x+c, y+r)
#   se copia de (fx+c, fy + r % fh).
# pelo: rectangulo (x, y, ancho, alto) de donde sale el pelo de las orejas nuevas.
# orejas: (ox, oy, w, h, d, cara_x, dibujo_x, dibujo_y): caja w x h x d en box UV en (ox, oy), todo de
#   pelo, con el dibujo (d x h desde dibujo_x, dibujo_y) en espejo en la cara interior (desde cara_x).
# parpado: pixeles (x, y) cuyo color va a (16,40), (17,40)...; pupila negra en (18,40).
# cajas: piezas nuevas sin dibujo (colas): (ox, oy, w, h, d, fx, fy, fw, fh, tono): caja en box UV,
#   toda de pelo del rectangulo (fx, fy, fw, fh), con el color al tono por ciento (la borla, oscura).
# boca: (x, y) del interior de la boca (0.31.0+, tools/bocas.py): lengua 2x2 en dos tonos y fondo
#   oscuro 2x2 en (x + 2, y).
# (Las especies nuevas de la tanda 1 y la champinaca solo estan en AnimalTextureEdit.java.)
ESPECIES = {
    # Vaca adulta (CowModel): ojos 2x2, orejas pintadas 3x4 a los lados de la cabeza.
    'vaca': dict(ref=64, boca=(60, 62),
                 blancos=[(x, y) for x in (6, 7, 12, 13) for y in (8, 9)],
                 pintadas=[(1, 7, 3, 4, 1, 11, 3), (16, 7, 3, 4, 16, 11, 3)],
                 pelo=(20, 10, 6, 4),
                 orejas=[(0, 40, 1, 4, 3, 4, 1, 7), (8, 40, 1, 4, 3, 8, 16, 7)],
                 parpado=[(6, 8), (7, 8)], pupila=True,
                 cajas=[(20, 40, 1, 4, 1, 20, 10, 6, 4, 100), (24, 40, 1, 4, 1, 20, 10, 6, 4, 100),
                        (28, 40, 1, 3, 1, 20, 10, 6, 4, 100), (32, 40, 2, 3, 2, 20, 10, 6, 4, 40)]),
    # Cria de vaca (BabyCowModel, cabeza 6x6x5 en (0,18)): el ojo dobla la esquina (columna de
    # delante y pixel de arriba del lado); orejas pintadas 2x2.
    'vaca_cria': dict(ref=64, boca=(60, 62),
                      blancos=[(5, 24), (5, 25), (10, 24), (10, 25), (4, 24), (11, 24)],
                      pintadas=[(1, 24, 2, 2, 1, 26, 2), (13, 24, 2, 2, 13, 26, 2)],
                      pelo=(0, 26, 5, 3),
                      orejas=[(0, 40, 1, 2, 2, 3, 1, 24), (8, 40, 1, 2, 2, 8, 13, 24)],
                      parpado=[(5, 24), (4, 24)], pupila=True,
                      cajas=[(20, 40, 1, 3, 1, 0, 26, 5, 3, 100), (24, 40, 1, 3, 1, 0, 26, 5, 3, 100),
                             (28, 40, 2, 2, 2, 0, 26, 5, 3, 40)]),
    # Oveja adulta (SheepModel, cabeza 6x6x8 en (0,0)): ojo de 2x1 en la fila 10 (pupila de
    # Minecraft en la columna de fuera); orejas pintadas a los lados (3x3, columnas 4-6 y 15-17).
    # La oreja nueva es de la piel de la cara.
    'oveja': dict(ref=64, boca=(60, 62),
                  blancos=[(8, 10), (9, 10), (12, 10), (13, 10)],
                  pintadas=[(4, 9, 3, 3, 4, 12, 2), (15, 9, 3, 3, 15, 12, 2)],
                  pelo=(8, 11, 6, 1),
                  orejas=[(0, 40, 1, 3, 3, 4, 4, 9), (8, 40, 1, 3, 3, 8, 15, 9)],
                  parpado=[(8, 9), (9, 9)], pupila=True,
                  cajas=[(20, 40, 2, 3, 1, 8, 11, 6, 1, 100)]),
    # Cria de oveja (BabySheepModel, cabeza 5x5x5 en (0,0)): ojo de 1 pixel (5,7) y (9,7); no
    # tiene orejas pintadas: las nuevas son de 1x1x2, de la piel de la cara, con el rosa de la
    # nariz por dentro.
    'oveja_cria': dict(ref=64, boca=(60, 62),
                       blancos=[(5, 7), (9, 7)],
                       pintadas=[],
                       pelo=(6, 7, 3, 1),
                       orejas=[(0, 40, 1, 1, 2, 3, 7, 8), (8, 40, 1, 1, 2, 8, 7, 8)],
                       parpado=[(5, 6), (5, 6)], pupila=True,
                       cajas=[(20, 40, 1, 2, 1, 6, 7, 3, 1, 100)]),
    # Lana de la oveja (adulta y cria): solo se agranda a 64x64.
    'oveja_lana': dict(ref=64, cajas=[(20, 40, 2, 3, 1, 42, 14, 6, 8, 100)]),
    'oveja_lana_cria': dict(ref=64, cajas=[(20, 40, 1, 2, 1, 15, 10, 6, 4, 100)]),
    # Subcapa de lana (SheepWoolUndercoatLayer, la geometria de la oveja): tiene huecos donde estaban
    # las orejas pintadas; se rellenan de lana para que no se vea la piel blanca debajo.
    'oveja_sublana': dict(ref=64,
                          pintadas=[(4, 9, 3, 3, 4, 12, 2), (15, 9, 3, 3, 15, 12, 2)]),
    # Cerdo adulto (PigModel / ColdPigModel, cabeza 8x8x8 en (0,0); templado, calido y frio): ojo de
    # 2x1 en la fila 11; orejas pintadas a los lados, columnas 4-6 y 17-19, filas 10-13 (la union de
    # las tres variantes: en la templada es mas pequena).
    'cerdo': dict(ref=64, boca=(60, 62),
                  blancos=[(8, 11), (9, 11), (14, 11), (15, 11)],
                  pintadas=[(4, 10, 3, 4, 4, 8, 2), (17, 10, 3, 4, 17, 8, 2), (49, 10, 4, 3, 49, 8, 2)],
                  pelo=(9, 1, 6, 4),
                  orejas=[(0, 40, 1, 4, 3, 4, 4, 10), (8, 40, 1, 4, 3, 8, 17, 10)],
                  parpado=[(8, 10), (9, 10)], pupila=True,
                  cajas=[(20, 40, 1, 1, 2, 9, 1, 6, 4, 100), (26, 40, 1, 2, 1, 9, 1, 6, 4, 100),
                         (30, 40, 1, 1, 1, 9, 1, 6, 4, 100)]),
    # Cria de cerdo (BabyPigModel, textura de 32x32, cabeza 7x6x6 en (0,15)): ojo de 1 pixel (7,23)
    # y (11,23); orejas pintadas 3x3, columnas 2-4 y 14-16, filas 22-24.
    'cerdo_cria': dict(ref=32, boca=(60, 62),
                       blancos=[(7, 23), (11, 23)],
                       pintadas=[(2, 22, 3, 3, 2, 25, 1), (14, 22, 3, 3, 14, 25, 1), (26, 10, 4, 3, 26, 13, 1)],
                       pelo=(7, 16, 5, 3),
                       orejas=[(0, 40, 1, 3, 3, 4, 2, 22), (8, 40, 1, 3, 3, 8, 14, 22)],
                       parpado=[(7, 22), (7, 22)], pupila=True,
                       cajas=[(20, 40, 1, 1, 1, 7, 16, 5, 3, 100), (24, 40, 1, 1, 1, 7, 16, 5, 3, 100)]),
}
TAMANO = 64  # lado de la salida, en pixeles de referencia


def _pelo(rect):
    x0, y0, w, h = rect
    return [(x0 + c, y0 + r) for r in range(h) for c in range(w)]


def editar_px(px, op, e):
    """Aplica los cambios del tipo e (dict de ESPECIES) en px (en pixeles de referencia); op es la original."""
    for x, y in e.get('blancos', []):
        px[y][x] = BLANCO
    for x, y, w, h, fx, fy, fh in e.get('pintadas', []):
        for r in range(h):
            for c in range(w):
                px[y + r][x + c] = op[fy + r % fh][fx + c]
    if e.get('orejas'):
        pelo = _pelo(e['pelo'])
        for ox, oy, w, h, d, cara_x, dx, dy in e['orejas']:
            k = 0
            for y in range(oy, oy + d + h):
                for x in range(ox, ox + 2 * d + 2 * w):
                    sx, sy = pelo[k % len(pelo)]
                    px[y][x] = op[sy][sx]
                    k += 5
            for r in range(h):
                for c in range(d):
                    px[oy + d + r][cara_x + c] = op[dy + r][dx + d - 1 - c]
    for i, (x, y) in enumerate(e.get('parpado', [])):
        px[40][16 + i] = op[y][x]
    if e.get('pupila'):
        px[40][18] = NEGRO
    if e.get('boca'):
        bx, by = e['boca']
        for y in range(2):
            for x in range(2):
                px[by + y][bx + x] = LENGUA if (x + y) % 2 == 0 else LENGUA_OSCURA
                px[by + y][bx + 2 + x] = BOCA
    for ox, oy, w, h, d, fx, fy, fw, fh, tono in e.get('cajas', []):
        pelo = _pelo((fx, fy, fw, fh))
        k = 0
        for y in range(oy, oy + d + h):
            for x in range(ox, ox + 2 * d + 2 * w):
                sx, sy = pelo[k % len(pelo)]
                px[y][x] = op[sy][sx] if tono == 100 else ('tono', op[sy][sx], tono)
                k += 5


def editar(tipo, ancho, alto, pix):
    """Copia editada, de TAMANO x TAMANO pixeles de referencia (en la escala de la entrada)."""
    e = ESPECIES[tipo]
    s = max(1, ancho // e['ref'])
    lado = max(ancho, TAMANO * s)
    alto_out = max(alto, TAMANO * s)
    vacio = (0, 0, 0, 0)
    # Se trabaja en pixeles de referencia (bloques de s x s) y al final se vuelve a la escala;
    # los pixeles copiados en espejo (dibujo de la oreja) se voltean tambien dentro del bloque.
    full = [list(f) + [vacio] * (lado - ancho) for f in pix] + [[vacio] * lado for _ in range(alto_out - alto)]
    out = [list(f) for f in full]
    n = lado // s
    m = alto_out // s
    op = [[(x, y) for x in range(n)] for y in range(m)]  # referencias a bloques
    px = [list(f) for f in op]
    editar_px(px, op, e)
    espejo = set()
    for ox, oy, w, h, d, cara_x, dx, dy in e.get('orejas', []):
        for r in range(h):
            for c in range(d):
                espejo.add((cara_x + c, oy + d + r))
    for y in range(m):
        for x in range(n):
            v = px[y][x]
            if v == op[y][x]:
                continue
            for by in range(s):
                for bx in range(s):
                    if isinstance(v, tuple) and len(v) == 4:
                        out[y * s + by][x * s + bx] = v
                    elif v[0] == 'tono':
                        (sx, sy), t = v[1], v[2]
                        c = full[sy * s + by][sx * s + bx]
                        out[y * s + by][x * s + bx] = (c[0] * t // 100, c[1] * t // 100, c[2] * t // 100, c[3])
                    else:
                        sx, sy = v
                        fx = s - 1 - bx if (x, y) in espejo else bx
                        out[y * s + by][x * s + bx] = full[sy * s + by][sx * s + fx]
    return lado, alto_out, out


if __name__ == '__main__':
    tipo, entrada, salida = sys.argv[1:4]
    with open(entrada, 'rb') as f:
        a, h, p = leer_png(f.read())
    a, h, p = editar(tipo, a, h, p)
    with open(salida, 'wb') as f:
        f.write(escribir_png(a, h, p))
    print('ok')
