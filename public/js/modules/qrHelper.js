/**
 * QR Code Generator Helper (matching iOS QrCodeGenerator.swift)
 * Uses qrcode-generator if loaded, with deterministic fallback image URL.
 */

export function buildExchangeUrl(leaderId = 'usr_pres_01', eventName = '') {
  const base = `${window.location.origin}/card/${encodeURIComponent(leaderId || 'usr_pres_01')}`;
  const trimmed = (eventName || '').trim();
  if (!trimmed) return base;
  return `${base}?event=${encodeURIComponent(trimmed)}`;
}

export function renderQrToCanvas(canvas, text, size = 320, darkColor = '#0F182E', lightColor = '#FFFFFF') {
  if (!canvas) return false;
  const ctx = canvas.getContext('2d');
  canvas.width = size;
  canvas.height = size;

  if (typeof window.qrcode === 'function') {
    try {
      const qr = window.qrcode(0, 'M');
      qr.addData(text);
      qr.make();
      const count = qr.getModuleCount();
      const quiet = 2;
      const total = count + quiet * 2;
      const cell = size / total;

      ctx.fillStyle = lightColor;
      ctx.fillRect(0, 0, size, size);
      ctx.fillStyle = darkColor;

      for (let r = 0; r < count; r++) {
        for (let c = 0; c < count; c++) {
          if (qr.isDark(r, c)) {
            ctx.fillRect(
              Math.floor((c + quiet) * cell),
              Math.floor((r + quiet) * cell),
              Math.ceil(cell),
              Math.ceil(cell)
            );
          }
        }
      }
      return true;
    } catch (e) {
      console.warn('[QR] Client encoder error, using fallback:', e);
    }
  }

  // Fallback remote QR image drawn onto canvas
  const img = new Image();
  img.crossOrigin = 'anonymous';
  img.onload = () => {
    ctx.fillStyle = lightColor;
    ctx.fillRect(0, 0, size, size);
    ctx.drawImage(img, 0, 0, size, size);
  };
  img.src = `https://api.qrserver.com/v1/create-qr-code/?size=${size}x${size}&data=${encodeURIComponent(text)}`;
  return false;
}

export function getQrFallbackImageUrl(text, size = 360) {
  return `https://api.qrserver.com/v1/create-qr-code/?size=${size}x${size}&data=${encodeURIComponent(text)}`;
}
