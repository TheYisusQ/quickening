"""Cambios de textura de la vaca animada (adulta y cria), sin dependencias (solo la biblioteca estandar).

Son los mismos que hace el mod en tiempo de ejecucion (CowTextureEdit.java); si se cambia uno, hay
que cambiar el otro. Coordenadas en pixeles de una textura de 64x64.

Uso como programa:
    python arte/herramientas/textura_vaca.py adulta|cria <entrada.png> <salida.png>
"""
import struct
import sys
import zlib

BLANCO = (255, 255, 255, 255)
NEGRO = (0, 0, 0, 255)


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


# --- Cambios ----------------------------------------------------------------------------------------

def _region_oreja(px, op, ox, oy, w, h, d, pelo, dibujo, cara_x):
    """Caja de oreja en box UV: todo de pelo y el dibujo (en espejo) en la cara interior."""
    k = 0
    for y in range(oy, oy + d + h):
        for x in range(ox, ox + 2 * d + 2 * w):
            px[y][x] = pelo[k % len(pelo)]
            k += 5
    ancho = len(dibujo[0])
    for r in range(len(dibujo)):
        for c in range(ancho):
            px[oy + d + r][cara_x + c] = dibujo[r][ancho - 1 - c]


def editar_adulta(px, op):
    """Vaca adulta (CowModel): px se edita, op es la original (sin tocar)."""
    for x in (6, 7, 12, 13):          # 1) ojos 2x2 en blanco (cara frontal)
        for y in (8, 9):
            px[y][x] = BLANCO
    oreja_d = [[op[7 + r][1 + c] for c in range(3)] for r in range(4)]   # cara este (+x)
    oreja_i = [[op[7 + r][16 + c] for c in range(3)] for r in range(4)]  # cara oeste
    for x0 in (1, 16):                # 2) orejas pintadas -> pelo de debajo
        for r in range(4):
            for c in range(3):
                px[7 + r][x0 + c] = op[11 + (r % 3)][x0 + c]
    pelo = [op[10 + r][20 + c] for r in range(4) for c in range(6)]  # nuca
    # 3) orejas 1x4x3 en (0,40) y (8,40); el dibujo en la cara interior
    _region_oreja(px, op, 0, 40, 1, 4, 3, pelo, oreja_d, 0 + 4)   # derecha (+x): oeste
    _region_oreja(px, op, 8, 40, 1, 4, 3, pelo, oreja_i, 8)       # izquierda: este
    px[40][16] = op[8][6]             # 4) parpado (gris del ojo) y pupila
    px[40][17] = op[8][7]
    px[40][18] = NEGRO


def editar_cria(px, op):
    """Cria (BabyCowModel): cabeza 6x6x5 en (0,18). El ojo dobla la esquina de la cabeza: una
    columna en la cara de delante (x=5 y x=10, filas 24-25) y el pixel de arriba en la del lado
    (x=4 y x=11, fila 24)."""
    for x in (5, 10):                 # 1) ojos en blanco
        for y in (24, 25):
            px[y][x] = BLANCO
    px[24][4] = px[24][11] = BLANCO
    oreja_d = [[op[24 + r][1 + c] for c in range(2)] for r in range(2)]   # cara este (+x)
    oreja_i = [[op[24 + r][13 + c] for c in range(2)] for r in range(2)]  # cara oeste
    for x0 in (1, 13):                # 2) orejas pintadas -> pelo de debajo
        for r in range(2):
            for c in range(2):
                px[24 + r][x0 + c] = op[26 + r][x0 + c]
    pelo = [op[26 + r][c] for r in range(3) for c in range(5)]  # lado de la cabeza
    # 3) orejas 1x2x2 en (0,40) y (8,40); el dibujo en la cara interior
    _region_oreja(px, op, 0, 40, 1, 2, 2, pelo, oreja_d, 0 + 3)   # derecha (+x): oeste
    _region_oreja(px, op, 8, 40, 1, 2, 2, pelo, oreja_i, 8)       # izquierda: este
    px[40][16] = op[24][5]            # 4) parpado: delante y lado, color de la fila de arriba del ojo
    px[40][17] = op[24][4]
    px[40][18] = NEGRO                # pupila


def editar(tipo, ancho, alto, pix):
    """Copia editada (64 de ancho, al menos 48 de alto)."""
    assert ancho == 64, 'solo texturas de 64 de ancho'
    op = [list(f) for f in pix] + [[(0, 0, 0, 0)] * ancho for _ in range(max(0, 48 - alto))]
    px = [list(f) for f in op]
    (editar_adulta if tipo == 'adulta' else editar_cria)(px, op)
    return ancho, len(px), px


if __name__ == '__main__':
    tipo, entrada, salida = sys.argv[1:4]
    with open(entrada, 'rb') as f:
        a, h, p = leer_png(f.read())
    a, h, p = editar(tipo, a, h, p)
    with open(salida, 'wb') as f:
        f.write(escribir_png(a, h, p))
    print('ok')
