import type { AssetKind, EditSettings, ExamId, ProcessedAsset } from '@/src/types/exam';

export function loadImageFromFile(file: File): Promise<{ image: HTMLImageElement; width: number; height: number }> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => {
      URL.revokeObjectURL(url);
      resolve({ image: img, width: img.naturalWidth, height: img.naturalHeight });
    };
    img.onerror = () => {
      URL.revokeObjectURL(url);
      reject(new Error('Could not read this image. Please try a JPG, PNG, or WebP file.'));
    };
    img.src = url;
  });
}

function canvasToBlob(canvas: HTMLCanvasElement, mime: string, quality?: number): Promise<Blob> {
  return new Promise((resolve, reject) => {
    canvas.toBlob(
      (blob) => {
        if (!blob) {
          reject(new Error('Failed to encode image.'));
          return;
        }
        resolve(blob);
      },
      mime,
      quality
    );
  });
}

function blobToDataUrl(blob: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result));
    reader.onerror = () => reject(new Error('Could not convert image preview.'));
    reader.readAsDataURL(blob);
  });
}

/**
 * Inserts spec-compliant JPEG COM (0xFF 0xFE) comment segments right before SOS (0xFF 0xDA)
 * so crisp low-detail signatures strictly satisfy portal minimum KB requirements
 * without degrading image quality or breaking JPEG headers.
 */
async function padJpegToMinBytes(blob: Blob, minBytes: number): Promise<Blob> {
  const buffer = await blob.arrayBuffer();
  const src = new Uint8Array(buffer);
  if (src.length >= minBytes) return blob;
  if (src.length < 4 || src[0] !== 0xff || src[1] !== 0xd8) return blob;

  // Walk segments to find Start of Scan (0xFF 0xDA)
  let insertOffset = 2;
  while (insertOffset + 3 < src.length) {
    if (src[insertOffset] !== 0xff) break;
    const marker = src[insertOffset + 1];
    // Standalone markers without length
    if (marker === 0xd8 || marker === 0xd9 || (marker >= 0xd0 && marker <= 0xd7) || marker === 0x01) {
      insertOffset += 2;
      continue;
    }
    if (marker === 0xda) {
      break;
    }
    const segLen = (src[insertOffset + 2] << 8) | src[insertOffset + 3];
    if (segLen < 2) break;
    insertOffset += 2 + segLen;
  }

  let remaining = minBytes - src.length;
  const chunks: Uint8Array[] = [];
  while (remaining > 0) {
    // Each COM segment adds 4 header bytes + payload bytes
    const maxPayload = 65500;
    const payloadLen = Math.min(maxPayload, Math.max(0, remaining - 4));
    const totalLen = payloadLen + 2;
    const seg = new Uint8Array(payloadLen + 4);
    seg[0] = 0xff;
    seg[1] = 0xfe;
    seg[2] = (totalLen >> 8) & 0xff;
    seg[3] = totalLen & 0xff;
    seg.fill(0x20, 4); // Harmless ASCII spaces
    chunks.push(seg);
    remaining -= seg.length;
  }

  const addedLength = chunks.reduce((acc, c) => acc + c.length, 0);
  const out = new Uint8Array(src.length + addedLength);
  out.set(src.subarray(0, insertOffset), 0);
  let pos = insertOffset;
  for (const chunk of chunks) {
    out.set(chunk, pos);
    pos += chunk.length;
  }
  out.set(src.subarray(insertOffset), pos);

  return new Blob([out], { type: 'image/jpeg' });
}

function applyPaperWhitening(
  ctx: CanvasRenderingContext2D,
  width: number,
  height: number,
  threshold: number
) {
  const imageData = ctx.getImageData(0, 0, width, height);
  const d = imageData.data;

  for (let i = 0; i < d.length; i += 4) {
    const r = d[i];
    const g = d[i + 1];
    const b = d[i + 2];
    const luma = 0.299 * r + 0.587 * g + 0.114 * b;

    if (luma >= threshold) {
      d[i] = 255;
      d[i + 1] = 255;
      d[i + 2] = 255;
    } else {
      // Darken ink smoothly while preserving stroke anti-aliasing
      const factor = Math.max(0.15, (luma / threshold) * 0.72);
      d[i] = Math.round(r * factor);
      d[i + 1] = Math.round(g * factor);
      d[i + 2] = Math.round(b * factor);
    }
  }

  ctx.putImageData(imageData, 0, 0);
}

function drawDateStamp(
  ctx: CanvasRenderingContext2D,
  width: number,
  height: number,
  name: string,
  dateStr: string
) {
  const lines: string[] = [];
  if (name.trim()) lines.push(name.trim().toUpperCase());
  if (dateStr.trim()) lines.push(`DOP: ${dateStr.trim()}`);
  if (lines.length === 0) return;

  const stripHeight = Math.max(26, Math.round(height * (lines.length === 2 ? 0.19 : 0.12)));
  const topY = height - stripHeight;

  ctx.fillStyle = '#ffffff';
  ctx.fillRect(0, topY, width, stripHeight);

  ctx.strokeStyle = '#0b1c30';
  ctx.lineWidth = Math.max(1, Math.round(height * 0.004));
  ctx.beginPath();
  ctx.moveTo(0, topY);
  ctx.lineTo(width, topY);
  ctx.stroke();

  const fontSize = Math.max(
    9,
    Math.min(Math.floor(stripHeight / (lines.length + 0.55)), Math.floor(width / 10))
  );
  ctx.fillStyle = '#000000';
  ctx.font = `700 ${fontSize}px "Instrument Sans", Arial, sans-serif`;
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';

  if (lines.length === 1) {
    ctx.fillText(lines[0], width / 2, topY + stripHeight / 2, width - 8);
  } else {
    ctx.fillText(lines[0], width / 2, topY + stripHeight * 0.34, width - 8);
    ctx.fillText(lines[1], width / 2, topY + stripHeight * 0.72, width - 8);
  }
}

export async function processImage(
  image: HTMLImageElement,
  examId: ExamId,
  kind: AssetKind,
  settings: EditSettings
): Promise<ProcessedAsset> {
  const targetW = Math.max(32, Math.min(2400, Math.round(settings.width)));
  const targetH = Math.max(32, Math.min(2400, Math.round(settings.height)));

  // Step 1: Rotate source onto a temp canvas if rotation != 0
  const rad = ((settings.rotation % 360) + 360) % 360;
  const swapAxes = rad === 90 || rad === 270;
  const srcW = image.naturalWidth;
  const srcH = image.naturalHeight;
  const rotW = swapAxes ? srcH : srcW;
  const rotH = swapAxes ? srcW : srcH;

  const rotCanvas = document.createElement('canvas');
  rotCanvas.width = rotW;
  rotCanvas.height = rotH;
  const rctx = rotCanvas.getContext('2d');
  if (!rctx) throw new Error('Canvas context is not available.');

  rctx.save();
  rctx.translate(rotW / 2, rotH / 2);
  rctx.rotate((rad * Math.PI) / 180);
  rctx.drawImage(image, -srcW / 2, -srcH / 2);
  rctx.restore();

  // Step 2: Render target canvas with exact pixel dimensions
  const outCanvas = document.createElement('canvas');
  outCanvas.width = targetW;
  outCanvas.height = targetH;
  const ctx = outCanvas.getContext('2d');
  if (!ctx) throw new Error('Canvas context is not available.');

  ctx.imageSmoothingEnabled = true;
  ctx.imageSmoothingQuality = 'high';

  // Always fill crisp white base for JPEG & exam portals
  ctx.fillStyle = '#ffffff';
  ctx.fillRect(0, 0, targetW, targetH);

  // Compute reserved area for date stamp if active on photo
  const showStamp =
    kind === 'photo' && settings.addDateStamp && (settings.stampName.trim() || settings.stampDate.trim());
  const drawAreaH = showStamp
    ? targetH - Math.max(26, Math.round(targetH * (settings.stampName.trim() && settings.stampDate.trim() ? 0.19 : 0.12)))
    : targetH;

  const zoom = Math.max(1, Math.min(3, settings.zoom));
  let drawW = targetW;
  let drawH = drawAreaH;

  if (settings.fitMode === 'cover') {
    const scale = Math.max(targetW / rotW, drawAreaH / rotH) * zoom;
    drawW = rotW * scale;
    drawH = rotH * scale;
  } else if (settings.fitMode === 'contain') {
    const scale = Math.min(targetW / rotW, drawAreaH / rotH) * zoom;
    drawW = rotW * scale;
    drawH = rotH * scale;
  } else {
    drawW = targetW * zoom;
    drawH = drawAreaH * zoom;
  }

  const maxOffsetX = Math.max(0, (drawW - targetW) / 2);
  const maxOffsetY = Math.max(0, (drawH - drawAreaH) / 2);
  const offsetX =
    settings.fitMode === 'contain' && drawW <= targetW
      ? (settings.panX / 100) * ((targetW - drawW) / 2)
      : (settings.panX / 100) * maxOffsetX;
  const offsetY =
    settings.fitMode === 'contain' && drawH <= drawAreaH
      ? (settings.panY / 100) * ((drawAreaH - drawH) / 2)
      : (settings.panY / 100) * maxOffsetY;

  const dx = (targetW - drawW) / 2 - offsetX;
  const dy = (drawAreaH - drawH) / 2 - offsetY;

  ctx.save();
  ctx.filter = `brightness(${settings.brightness}%) contrast(${settings.contrast}%)`;
  ctx.drawImage(rotCanvas, dx, dy, drawW, drawH);
  ctx.restore();

  if (kind === 'signature' && settings.whitenPaper) {
    applyPaperWhitening(ctx, targetW, drawAreaH, settings.threshold);
  }

  if (showStamp) {
    drawDateStamp(ctx, targetW, targetH, settings.stampName, settings.stampDate);
  }

  // Step 3: Encode & binary-search JPEG quality to fit strictly inside [minKB, maxKB]
  const minBytes = Math.max(0, Math.round(settings.minKB * 1024));
  const maxBytes = Math.max(minBytes + 1024, Math.round(settings.maxKB * 1024));
  const aimBytes = Math.round(maxBytes * 0.86);

  let finalBlob: Blob;
  let qualityUsed = 0.92;
  let paddedToMin = false;

  if (settings.format === 'image/png') {
    finalBlob = await canvasToBlob(outCanvas, 'image/png');
    qualityUsed = 1;
  } else {
    // Check highest reasonable quality first
    const highBlob = await canvasToBlob(outCanvas, 'image/jpeg', 0.95);
    if (highBlob.size <= maxBytes) {
      finalBlob = highBlob;
      qualityUsed = 0.95;
    } else {
      let lo = 0.08;
      let hi = 0.94;
      let bestBlob = await canvasToBlob(outCanvas, 'image/jpeg', lo);
      let bestQ = lo;

      for (let i = 0; i < 8; i++) {
        const mid = (lo + hi) / 2;
        const candidate = await canvasToBlob(outCanvas, 'image/jpeg', mid);
        if (candidate.size <= maxBytes) {
          bestBlob = candidate;
          bestQ = mid;
          if (candidate.size >= aimBytes) {
            break;
          }
          lo = mid;
        } else {
          hi = mid;
        }
      }
      finalBlob = bestBlob;
      qualityUsed = Number(bestQ.toFixed(2));
    }

    // If still below minBytes (e.g. very clean white signature), try q=0.99 then add compliant COM padding
    if (finalBlob.size < minBytes) {
      const q99 = await canvasToBlob(outCanvas, 'image/jpeg', 0.99);
      if (q99.size <= maxBytes && q99.size > finalBlob.size) {
        finalBlob = q99;
        qualityUsed = 0.99;
      }
      if (finalBlob.size < minBytes) {
        // Aim slightly above minBytes (+0.5 KB headroom) while staying safely below maxBytes
        const safeTarget = Math.min(maxBytes - 256, minBytes + 512);
        finalBlob = await padJpegToMinBytes(finalBlob, Math.max(minBytes, safeTarget));
        paddedToMin = true;
      }
    }
  }

  const sizeBytes = finalBlob.size;
  const sizeKB = Number((sizeBytes / 1024).toFixed(1));
  const limitStatus: 'ok' | 'under' | 'over' =
    sizeBytes < minBytes ? 'under' : sizeBytes > maxBytes ? 'over' : 'ok';

  const ext = settings.format === 'image/png' ? 'png' : 'jpg';
  const kindLabel = kind === 'photo' ? 'Photo' : 'Sign';
  const filename = `${examId.toUpperCase()}_${kindLabel}_${targetW}x${targetH}_${Math.round(sizeKB)}KB.${ext}`;
  const dataUrl = await blobToDataUrl(finalBlob);

  return {
    blob: finalBlob,
    dataUrl,
    width: targetW,
    height: targetH,
    sizeBytes,
    sizeKB,
    qualityUsed,
    format: settings.format,
    paddedToMin,
    withinLimit: limitStatus === 'ok',
    limitStatus,
    filename,
  };
}

export function triggerBlobDownload(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  setTimeout(() => URL.revokeObjectURL(url), 1500);
}

export function dataUrlToUint8Array(dataUrl: string): Uint8Array {
  const base64 = dataUrl.split(',')[1] ?? '';
  const binary = atob(base64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

export function dataUrlToBlob(dataUrl: string, mimeFallback = 'image/jpeg'): Blob {
  const header = dataUrl.split(',')[0] ?? '';
  const mimeMatch = header.match(/data:([^;]+)/);
  const mime = mimeMatch ? mimeMatch[1] : mimeFallback;
  const bytes = dataUrlToUint8Array(dataUrl);
  return new Blob([bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength) as ArrayBuffer], {
    type: mime,
  });
}

/**
 * Ensures any processed image (including PNG) is available as JPEG bytes for PDF embedding.
 */
export async function ensureJpegBytes(
  dataUrl: string,
  width: number,
  height: number
): Promise<Uint8Array> {
  if (dataUrl.startsWith('data:image/jpeg')) {
    return dataUrlToUint8Array(dataUrl);
  }
  const img = await new Promise<HTMLImageElement>((resolve, reject) => {
    const el = new Image();
    el.onload = () => resolve(el);
    el.onerror = () => reject(new Error('Failed to load image for PDF export.'));
    el.src = dataUrl;
  });
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext('2d');
  if (!ctx) throw new Error('Canvas not available.');
  ctx.fillStyle = '#ffffff';
  ctx.fillRect(0, 0, width, height);
  ctx.drawImage(img, 0, 0, width, height);
  const jpegUrl = canvas.toDataURL('image/jpeg', 0.94);
  return dataUrlToUint8Array(jpegUrl);
}
