export const dynamic = 'force-dynamic'

export function GET(request: Request) {
  if (process.env.CHECKOUT_PREVIEW !== 'true') return new Response(null, { status: 404 })
  const objects = ['<< /Type /Catalog /Pages 2 0 R >>', '<< /Type /Pages /Kids [3 0 R 5 0 R 7 0 R] /Count 3 >>']
  for (let page = 1; page <= 3; page++) {
    const lines = [`Lesson notes - page ${page}`, '', 'Sample document for the lesson viewer.', '',
      ...Array.from({ length: 19 }, (_, index) => `Reading line ${index + 1}: Clear explanations and regular practice build understanding.`),
      '', `End of page ${page}. Continue scrolling inside the viewer.`]
    const stream = `BT /F1 12 Tf 16 TL 38 678 Td ${lines.map((line, index) => `${index ? 'T* ' : ''}(${line}) Tj`).join('\n')} ET`
    objects.push(`<< /Type /Page /Parent 2 0 R /MediaBox [0 0 512 720] /Resources << /Font << /F1 9 0 R >> >> /Contents ${2 * page + 2} 0 R >>`)
    objects.push(`<< /Length ${stream.length} >>\nstream\n${stream}\nendstream`)
  }
  objects.push('<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>')
  let pdf = '%PDF-1.4\n'
  const offsets = [0]
  objects.forEach((object, index) => { offsets.push(pdf.length); pdf += `${index + 1} 0 obj\n${object}\nendobj\n` })
  const xref = pdf.length
  pdf += `xref\n0 ${offsets.length}\n0000000000 65535 f \n`
  offsets.slice(1).forEach(offset => { pdf += `${String(offset).padStart(10, '0')} 00000 n \n` })
  pdf += `trailer\n<< /Size ${offsets.length} /Root 1 0 R >>\nstartxref\n${xref}\n%%EOF`
  return new Response(pdf, { headers: { 'Content-Type': 'application/pdf', 'Cache-Control': 'no-store', 'Content-Disposition': `${new URL(request.url).searchParams.has('download') ? 'attachment' : 'inline'}; filename="lesson-notes.pdf"` } })
}
