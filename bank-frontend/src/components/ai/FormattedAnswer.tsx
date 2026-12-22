interface FormattedAnswerProps {
  content: string;
}

function renderInline(text: string) {
  const parts = text.split(/(\*\*[^*]+\*\*|\*[^*\n]+\*|`[^`]+`)/g);
  return parts.map((part, i) => {
    if (part.startsWith("**") && part.endsWith("**")) {
      return (
        <strong key={i} className="font-semibold text-foreground">
          {part.slice(2, -2)}
        </strong>
      );
    }
    if (part.startsWith("*") && part.endsWith("*") && part.length > 2) {
      return (
        <em key={i} className="italic text-muted-foreground">
          {part.slice(1, -1)}
        </em>
      );
    }
    if (part.startsWith("`") && part.endsWith("`")) {
      return (
        <code key={i} className="rounded bg-muted px-1 py-0.5 font-mono text-xs">
          {part.slice(1, -1)}
        </code>
      );
    }
    return <span key={i}>{part}</span>;
  });
}

/**
 * XSS-safe React renderer for structured AI responses:
 * supports headings, bullet/numbered lists, bold, inline code, and Markdown pipe tables.
 */
export function FormattedAnswer({ content }: FormattedAnswerProps) {
  const lines = content.split("\n");
  const blocks: JSX.Element[] = [];
  let listItems: string[] = [];
  let listOrdered = false;
  let tableRows: string[][] = [];

  const isSeparatorRow = (cells: string[]) =>
    cells.length > 0 && cells.every((c) => /^:?-{2,}:?$/.test(c.trim()));

  const flushList = (keyBase: number) => {
    if (listItems.length === 0) return;
    if (listOrdered) {
      blocks.push(
        <ol key={`ol-${keyBase}`} className="list-decimal pl-5 space-y-1 text-sm leading-relaxed">
          {listItems.map((item, idx) => (
            <li key={idx}>{renderInline(item)}</li>
          ))}
        </ol>
      );
    } else {
      blocks.push(
        <ul key={`ul-${keyBase}`} className="list-disc pl-5 space-y-1 text-sm leading-relaxed">
          {listItems.map((item, idx) => (
            <li key={idx}>{renderInline(item)}</li>
          ))}
        </ul>
      );
    }
    listItems = [];
  };

  const flushTable = (keyBase: number) => {
    if (tableRows.length === 0) return;
    const filtered = tableRows.filter((r) => !isSeparatorRow(r));
    if (filtered.length > 0) {
      const [header, ...body] = filtered;
      blocks.push(
        <div key={`tbl-${keyBase}`} className="my-2 overflow-x-auto rounded-lg border border-border">
          <table className="w-full border-collapse text-xs">
            <thead className="bg-muted/60">
              <tr>
                {header.map((cell, ci) => (
                  <th key={ci} className="border-b border-border px-2.5 py-1.5 text-left font-semibold">
                    {renderInline(cell)}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {body.map((row, ri) => (
                <tr key={ri} className="border-b border-border/60 last:border-b-0">
                  {row.map((cell, ci) => (
                    <td key={ci} className="px-2.5 py-1.5 align-top leading-relaxed">
                      {renderInline(cell)}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      );
    }
    tableRows = [];
  };

  lines.forEach((rawLine, idx) => {
    const line = rawLine.trim();
    if (!line) {
      flushList(idx);
      flushTable(idx);
      return;
    }
    if (line.startsWith("|") && line.endsWith("|")) {
      flushList(idx);
      tableRows.push(line.slice(1, -1).split("|").map((c) => c.trim()));
      return;
    }
    flushTable(idx);
    if (/^[-*•]\s+/.test(line)) {
      if (listItems.length > 0 && listOrdered) flushList(idx);
      listOrdered = false;
      listItems.push(line.replace(/^[-*•]\s+/, ""));
      return;
    }
    if (/^\d+\.\s+/.test(line)) {
      if (listItems.length > 0 && !listOrdered) flushList(idx);
      listOrdered = true;
      listItems.push(line.replace(/^\d+\.\s+/, ""));
      return;
    }
    flushList(idx);
    if (line.startsWith("### ")) {
      blocks.push(<h4 key={idx} className="mt-2 mb-1 text-sm font-semibold">{renderInline(line.slice(4))}</h4>);
    } else if (line.startsWith("## ")) {
      blocks.push(<h3 key={idx} className="mt-2 mb-1 text-base font-semibold">{renderInline(line.slice(3))}</h3>);
    } else {
      blocks.push(<p key={idx} className="text-sm leading-relaxed">{renderInline(line)}</p>);
    }
  });

  flushList(lines.length);
  flushTable(lines.length + 1);
  return <div className="space-y-2">{blocks}</div>;
}
