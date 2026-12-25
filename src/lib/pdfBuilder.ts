export interface PdfImageItem {
  label: string;
  sublabel: string;
  jpegBytes: Uint8Array;
  pixelWidth: number;
  pixelHeight: number;
}

function escapePdfText(text: string): string {
  return text
    .replace(/[^\x20-\x7E]/g, ' ')
    .replace(/\\/g, '\\\\')
    .replace(/\(/g, '\\(')
    .replace(/\)/g, '\\)');
}

/**
 * Zero-dependency pure client-side PDF 1.4 generator.
 * Places 1 or 2 JPEG images cleanly on an A4 sheet (595.28 x 841.89 pt)
 * with exact byte-offset xref table.
 */
export function buildExamPdfBlob(title: string, subtitle: string, items: PdfImageItem[]): Blob {
  const enc = new TextEncoder();
  const pageW = 595.28;
  const pageH = 841.89;

  const chunks: Uint8Array[] = [];
  let byteOffset = 0;
  const offsets: number[] = [0]; // Object 0 is free

  const pushStr = (s: string) => {
    const b = enc.encode(s);
    chunks.push(b);
    byteOffset += b.length;
  };

  const pushBytes = (b: Uint8Array) => {
    chunks.push(b);
    byteOffset += b.length;
  };

  const beginObj = (num: number) => {
    offsets[num] = byteOffset;
    pushStr(`${num} 0 obj\n`);
  };

  const endObj = () => {
    pushStr('\nendobj\n');
  };

  pushStr('%PDF-1.4\n%\xFF\xFF\xFF\xFF\n');

  // Object 1: Catalog
  // Object 2: Pages
  // Object 3: Page
  // Object 4: Font Helvetica
  // Object 5: Font Helvetica-Bold
  // Objects 6..(5+n): Image XObjects
  // Object (6+n): Content stream
  const imgObjStart = 6;
  const contentObjNum = imgObjStart + items.length;

  beginObj(1);
  pushStr('<< /Type /Catalog /Pages 2 0 R >>');
  endObj();

  beginObj(2);
  pushStr('<< /Type /Pages /Kids [3 0 R] /Count 1 >>');
  endObj();

  const xObjectDict = items.map((_, i) => `/Im${i} ${imgObjStart + i} 0 R`).join(' ');
  beginObj(3);
  pushStr(
    `<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${pageW.toFixed(2)} ${pageH.toFixed(2)}] ` +
      `/Resources << /Font << /F1 4 0 R /F2 5 0 R >> /XObject << ${xObjectDict} >> >> ` +
      `/Contents ${contentObjNum} 0 R >>`
  );
  endObj();

  beginObj(4);
  pushStr('<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>');
  endObj();

  beginObj(5);
  pushStr('<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>');
  endObj();

  items.forEach((item, idx) => {
    beginObj(imgObjStart + idx);
    pushStr(
      `<< /Type /XObject /Subtype /Image /Width ${item.pixelWidth} /Height ${item.pixelHeight} ` +
        `/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${item.jpegBytes.length} >>\nstream\n`
    );
    pushBytes(item.jpegBytes);
    pushStr('\nendstream');
    endObj();
  });

  // Build Page Content Stream
  const ops: string[] = [];
  // Top Navy Header Rule
  ops.push('0.086 0.200 0.478 rg');
  ops.push('48 776 499.28 2 re f');

  // Brand title
  ops.push('BT /F2 18 Tf 0.086 0.200 0.478 rg 48 788 Td (EasyPDF) Tj ET');
  ops.push(`BT /F1 10 Tf 0.263 0.275 0.329 rg 48 756 Td (${escapePdfText(title)}) Tj ET`);
  ops.push(`BT /F1 9 Tf 0.451 0.463 0.525 rg 48 742 Td (${escapePdfText(subtitle)}) Tj ET`);

  // Place images neatly
  if (items.length === 1) {
    const item = items[0];
    const maxBoxW = 340;
    const maxBoxH = 400;
    const scale = Math.min(maxBoxW / item.pixelWidth, maxBoxH / item.pixelHeight);
    const drawW = item.pixelWidth * scale;
    const drawH = item.pixelHeight * scale;
    const x = (pageW - drawW) / 2;
    const y = 690 - drawH - 20;

    // Subtle hairline frame
    ops.push('0.765 0.773 0.843 RG 0.75 w');
    ops.push(`${(x - 8).toFixed(2)} ${(y - 8).toFixed(2)} ${(drawW + 16).toFixed(2)} ${(drawH + 16).toFixed(2)} re S`);

    ops.push('q');
    ops.push(`${drawW.toFixed(2)} 0 0 ${drawH.toFixed(2)} ${x.toFixed(2)} ${y.toFixed(2)} cm`);
    ops.push('/Im0 Do');
    ops.push('Q');

    ops.push(`BT /F2 12 Tf 0.043 0.110 0.188 rg ${x.toFixed(2)} ${(y - 34).toFixed(2)} Td (${escapePdfText(item.label)}) Tj ET`);
    ops.push(`BT /F1 9.5 Tf 0.263 0.275 0.329 rg ${x.toFixed(2)} ${(y - 50).toFixed(2)} Td (${escapePdfText(item.sublabel)}) Tj ET`);
  } else {
    const cardW = 236;
    const gap = 27.28;
    const startX = 48;
    const topY = 696;
    const cardH = 310;

    items.slice(0, 2).forEach((item, idx) => {
      const cx = startX + idx * (cardW + gap);
      const cy = topY - cardH;

      ops.push('0.937 0.957 1.000 rg');
      ops.push(`${cx.toFixed(2)} ${cy.toFixed(2)} ${cardW.toFixed(2)} ${cardH.toFixed(2)} re f`);
      ops.push('0.765 0.773 0.843 RG 0.75 w');
      ops.push(`${cx.toFixed(2)} ${cy.toFixed(2)} ${cardW.toFixed(2)} ${cardH.toFixed(2)} re S`);

      const innerMaxW = cardW - 36;
      const innerMaxH = cardH - 96;
      const scale = Math.min(innerMaxW / item.pixelWidth, innerMaxH / item.pixelHeight);
      const drawW = item.pixelWidth * scale;
      const drawH = item.pixelHeight * scale;
      const ix = cx + (cardW - drawW) / 2;
      const iy = cy + 68 + (innerMaxH - drawH) / 2;

      ops.push('1 1 1 rg');
      ops.push(`${ix.toFixed(2)} ${iy.toFixed(2)} ${drawW.toFixed(2)} ${drawH.toFixed(2)} re f`);

      ops.push('q');
      ops.push(`${drawW.toFixed(2)} 0 0 ${drawH.toFixed(2)} ${ix.toFixed(2)} ${iy.toFixed(2)} cm`);
      ops.push(`/Im${idx} Do`);
      ops.push('Q');

      ops.push(`BT /F2 11 Tf 0.043 0.110 0.188 rg ${(cx + 18).toFixed(2)} ${(cy + 36).toFixed(2)} Td (${escapePdfText(item.label)}) Tj ET`);
      ops.push(`BT /F1 8.5 Tf 0.263 0.275 0.329 rg ${(cx + 18).toFixed(2)} ${(cy + 21).toFixed(2)} Td (${escapePdfText(item.sublabel)}) Tj ET`);
    });
  }

  // Footer note
  ops.push(
    'BT /F1 8.5 Tf 0.451 0.463 0.525 rg 48 48 Td (Generated on-device with EasyPDF (easypdf.website). Verify limits in your official exam notification.) Tj ET'
  );

  const streamStr = ops.join('\n');
  const streamBytes = enc.encode(streamStr);

  beginObj(contentObjNum);
  pushStr(`<< /Length ${streamBytes.length} >>\nstream\n`);
  pushBytes(streamBytes);
  pushStr('\nendstream');
  endObj();

  // Cross-reference table
  const xrefOffset = byteOffset;
  const totalObjs = contentObjNum + 1;
  pushStr(`xref\n0 ${totalObjs}\n`);
  pushStr('0000000000 65535 f \n');
  for (let i = 1; i < totalObjs; i++) {
    pushStr(`${String(offsets[i]).padStart(10, '0')} 00000 n \n`);
  }

  pushStr(`trailer\n<< /Size ${totalObjs} /Root 1 0 R >>\nstartxref\n${xrefOffset}\n%%EOF\n`);

  return new Blob(chunks as BlobPart[], { type: 'application/pdf' });
}
