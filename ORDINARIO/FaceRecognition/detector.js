export const CODIGO_DETECTOR = `
function detectarRostros(datos, ancho, alto) {
  const total = ancho * alto;
  const mascara = new Uint8Array(total);

  for (let i = 0; i < total; i++) {
    const r = datos[i * 4];
    const g = datos[i * 4 + 1];
    const b = datos[i * 4 + 2];
    const cb = 128 - 0.168736 * r - 0.331264 * g + 0.5 * b;
    const cr = 128 + 0.5 * r - 0.418688 * g - 0.081312 * b;
    if (cb >= 77 && cb <= 127 && cr >= 133 && cr <= 173 && r > 60 && r > b) {
      mascara[i] = 1;
    }
  }

  const limpia = new Uint8Array(total);
  for (let y = 1; y < alto - 1; y++) {
    for (let x = 1; x < ancho - 1; x++) {
      let vecinos = 0;
      for (let dy = -1; dy <= 1; dy++) {
        for (let dx = -1; dx <= 1; dx++) {
          vecinos += mascara[(y + dy) * ancho + x + dx];
        }
      }
      limpia[y * ancho + x] = vecinos >= 5 ? 1 : 0;
    }
  }

  const visitado = new Uint8Array(total);
  const rostros = [];
  const pila = [];
  const areaMinima = total * 0.012;

  for (let inicio = 0; inicio < total; inicio++) {
    if (!limpia[inicio] || visitado[inicio]) continue;

    let area = 0;
    let minX = ancho;
    let minY = alto;
    let maxX = 0;
    let maxY = 0;
    pila.push(inicio);
    visitado[inicio] = 1;

    while (pila.length > 0) {
      const actual = pila.pop();
      const x = actual % ancho;
      const y = (actual - x) / ancho;
      area++;
      if (x < minX) minX = x;
      if (x > maxX) maxX = x;
      if (y < minY) minY = y;
      if (y > maxY) maxY = y;

      const vecinos = [actual - 1, actual + 1, actual - ancho, actual + ancho];
      for (let k = 0; k < 4; k++) {
        const v = vecinos[k];
        if (v < 0 || v >= total || visitado[v] || !limpia[v]) continue;
        if (k < 2 && Math.floor(v / ancho) !== y) continue;
        visitado[v] = 1;
        pila.push(v);
      }
    }

    const w = maxX - minX + 1;
    const h = maxY - minY + 1;
    const proporcion = w / h;
    const relleno = area / (w * h);
    if (area >= areaMinima && proporcion >= 0.5 && proporcion <= 1.4 && relleno >= 0.55) {
      rostros.push({
        x: minX / ancho,
        y: minY / alto,
        ancho: w / ancho,
        alto: h / alto,
        confianza: Math.min(1, relleno * (1 - Math.abs(proporcion - 0.78))),
      });
    }
  }

  return rostros.sort((a, b) => b.ancho * b.alto - a.ancho * a.alto);
}
`;

export const HTML_ANALIZADOR = `<!DOCTYPE html>
<html><body>
<canvas id="lienzo"></canvas>
<script>
${CODIGO_DETECTOR}
function analizar(origen) {
  const imagen = new Image();
  imagen.onload = function () {
    const escala = Math.min(1, 200 / Math.max(imagen.width, imagen.height));
    const ancho = Math.max(1, Math.round(imagen.width * escala));
    const alto = Math.max(1, Math.round(imagen.height * escala));
    const lienzo = document.getElementById('lienzo');
    lienzo.width = ancho;
    lienzo.height = alto;
    const contexto = lienzo.getContext('2d');
    contexto.drawImage(imagen, 0, 0, ancho, alto);
    const datos = contexto.getImageData(0, 0, ancho, alto).data;
    window.ReactNativeWebView.postMessage(JSON.stringify(detectarRostros(datos, ancho, alto)));
  };
  imagen.onerror = function () {
    window.ReactNativeWebView.postMessage('error');
  };
  imagen.src = origen;
}
</script>
</body></html>`;
