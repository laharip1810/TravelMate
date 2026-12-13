/**
 * Minimal, safe Markdown renderer for AI replies (headings, bullet lists, bold, paragraphs).
 * Renders React elements only - never injects raw HTML.
 */
function inline(text, keyPrefix) {
  const parts = text.split(/(\*\*[^*]+\*\*)/g);
  return parts.map((p, i) => (p.startsWith('**') && p.endsWith('**')
    ? <strong key={`${keyPrefix}-${i}`}>{p.slice(2, -2)}</strong>
    : <span key={`${keyPrefix}-${i}`}>{p}</span>));
}

export default function Markdown({ text = '' }) {
  const lines = text.replace(/\r/g, '').split('\n');
  const out = [];
  let list = [];
  const flush = () => {
    if (list.length) {
      out.push(<ul key={`ul-${out.length}`}>{list.map((l, i) => <li key={i}>{inline(l, `li-${out.length}-${i}`)}</li>)}</ul>);
      list = [];
    }
  };
  lines.forEach((raw, idx) => {
    const line = raw.trimEnd();
    if (/^\s*[-*•]\s+/.test(line)) { list.push(line.replace(/^\s*[-*•]\s+/, '')); return; }
    if (/^\s*\d+\.\s+/.test(line)) { list.push(line.replace(/^\s*\d+\.\s+/, '')); return; }
    flush();
    if (!line.trim()) return;
    const h = line.match(/^#{1,6}\s+(.*)$/);
    if (h) { out.push(<h5 key={idx}>{inline(h[1], `h-${idx}`)}</h5>); return; }
    out.push(<p key={idx}>{inline(line, `p-${idx}`)}</p>);
  });
  flush();
  return <div>{out}</div>;
}
