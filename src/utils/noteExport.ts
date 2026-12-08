/**
 * Client-side Note Exporters (TXT & Real Binary PDF 1.4 Blob)
 * Avoids window.open() to comply with sandbox/iframe runtime constraints.
 */

function sanitizeFilename(raw: string): string {
  return (raw || 'EdgeNote').replace(/[^a-zA-Z0-9_\-\u0980-\u09FF ]+/g, '').trim() || 'EdgeNote';
}

function triggerDownload(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function exportNoteAsTxt(title: string, plainContent: string) {
  const cleanTitle = title.trim() || 'Untitled Note';
  const payload = `${cleanTitle}\n${'='.repeat(32)}\n\n${plainContent}`;
  const blob = new Blob([payload], { type: 'text/plain;charset=utf-8' });
  triggerDownload(blob, `${sanitizeFilename(cleanTitle)}.txt`);
}

function escapePdfText(input: string): string {
  // Replace non-ASCII chars for standard Helvetica Type1 compatibility, preserving readable punctuation
  const asciiSafe = input
    .replace(/[\u2018\u2019]/g, "'")
    .replace(/[\u201C\u201D]/g, '"')
    .replace(/[\u2013\u2014]/g, '-')
    .replace(/\u2610/g, '[ ]')
    .replace(/\u2611/g, '[x]')
    .replace(/[^\x20-\x7E]/g, '?');

  return asciiSafe
    .replace(/\\/g, '\\\\')
    .replace(/\(/g, '\\(')
    .replace(/\)/g, '\\)');
}

function wrapLines(text: string, maxChars = 78): string[] {
  const result: string[] = [];
  for (const para of text.split(/\r?\n/)) {
    if (!para) {
      result.push('');
      continue;
    }
    const words = para.split(/\s+/);
    let current = '';
    for (const w of words) {
      if (!current) {
        current = w;
      } else if (current.length + 1 + w.length <= maxChars) {
        current += ' ' + w;
      } else {
        result.push(current);
        current = w;
      }
    }
    if (current) result.push(current);
  }
  return result.length > 0 ? result : [''];
}

export function exportNoteAsPdf(title: string, plainContent: string) {
  const cleanTitle = title.trim() || 'Untitled Note';
  const bodyLines = wrapLines(plainContent || '');
  const linesPerPage = 44;
  const pages: string[][] = [];

  for (let i = 0; i < bodyLines.length; i += linesPerPage) {
    pages.push(bodyLines.slice(i, i + linesPerPage));
  }
  if (pages.length === 0) pages.push(['']);

  const objects: string[] = [];
  const addObj = (body: string) => {
    objects.push(body);
    return objects.length;
  };

  // Reserve 1 (Catalog) and 2 (Pages) placeholders
  const catalogId = addObj('');
  const pagesId = addObj('');
  const fontBoldId = addObj('<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>');
  const fontRegId = addObj('<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>');

  const pageIds: number[] = [];

  pages.forEach((lines, pageIdx) => {
    const streamCmds: string[] = ['BT'];
    let y = 780;

    if (pageIdx === 0) {
      streamCmds.push(`/F1 18 Tf 54 ${y} Td (${escapePdfText(cleanTitle)}) Tj`);
      y -= 30;
      streamCmds.push(`0 -30 Td /F2 11 Tf`);
    } else {
      streamCmds.push(`/F2 11 Tf 54 ${y} Td`);
    }

    lines.forEach((line, idx) => {
      if (idx > 0 || pageIdx === 0) {
        if (idx > 0) streamCmds.push('0 -15 Td');
      }
      streamCmds.push(`(${escapePdfText(line)}) Tj`);
    });
    streamCmds.push('ET');

    const streamStr = streamCmds.join('\n');
    const contentId = addObj(`<< /Length ${streamStr.length} >>\nstream\n${streamStr}\nendstream`);
    const pageId = addObj(
      `<< /Type /Page /Parent ${pagesId} 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 ${fontBoldId} 0 R /F2 ${fontRegId} 0 R >> >> /Contents ${contentId} 0 R >>`
    );
    pageIds.push(pageId);
  });

  objects[catalogId - 1] = `<< /Type /Catalog /Pages ${pagesId} 0 R >>`;
  objects[pagesId - 1] = `<< /Type /Pages /Kids [${pageIds.map((id) => `${id} 0 R`).join(' ')}] /Count ${pageIds.length} >>`;

  let pdf = '%PDF-1.4\n';
  const offsets: number[] = [0];
  objects.forEach((obj, idx) => {
    offsets.push(pdf.length);
    pdf += `${idx + 1} 0 obj\n${obj}\nendobj\n`;
  });

  const xrefStart = pdf.length;
  pdf += `xref\n0 ${objects.length + 1}\n`;
  pdf += '0000000000 65535 f \n';
  for (let i = 1; i <= objects.length; i++) {
    pdf += `${String(offsets[i]).padStart(10, '0')} 00000 n \n`;
  }
  pdf += `trailer\n<< /Size ${objects.length + 1} /Root ${catalogId} 0 R >>\nstartxref\n${xrefStart}\n%%EOF`;

  const blob = new Blob([pdf], { type: 'application/pdf' });
  triggerDownload(blob, `${sanitizeFilename(cleanTitle)}.pdf`);
}
