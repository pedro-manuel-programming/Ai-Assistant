const total = (data, type) => data
  .filter((item) => item.tokenType === type)
  .reduce((sum, item) => sum + Number(item.tokens || 0), 0);

export default function UsageSummary({ data }) {
  const input = total(data, "input");
  const output = total(data, "output");
  const highest = Math.max(input, output, 1);
  const models = data.reduce((summary, item) => {
    const current = summary[item.model] || { model: item.model || "Unknown model", input: 0, output: 0 };
    current[item.tokenType] += Number(item.tokens || 0);
    summary[item.model] = current;
    return summary;
  }, {});
  return (
    <div className="grid self-start gap-4 py-4">
      <div className="grid gap-3 sm:grid-cols-2">
        {[{ label: "Input tokens", value: input, color: "bg-sky-400" }, { label: "Output tokens", value: output, color: "bg-violet-400" }].map((item) => (
          <div key={item.label} className="grid gap-2 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-4">
            <div className="flex items-center justify-between text-xs text-[var(--color-text-muted)]">
              <span>{item.label}</span>
              <strong className="text-[var(--color-text)]">{item.value.toLocaleString()}</strong>
            </div>
            <div className="h-3 overflow-hidden rounded-full bg-[var(--color-surface)]">
              <div className={`h-full rounded-full ${item.color}`} style={{ width: `${(item.value / highest) * 100}%` }} />
            </div>
          </div>
        ))}
      </div>
      <div className="usage-table-scroll overflow-hidden rounded-xl border border-[var(--color-border)]">
        <table className="w-full text-left text-xs">
          <thead className="bg-[var(--color-surface-elevated)] text-[var(--color-text-muted)]">
            <tr>
              <th className="px-3 py-2 font-medium">Model</th>
              <th className="px-3 py-2 text-right font-medium">Input tokens</th>
              <th className="px-3 py-2 text-right font-medium">Output tokens</th>
            </tr>
          </thead>
          <tbody className="usage-table-body divide-y divide-[var(--color-border)]">
            {Object.values(models).map((item) => (
              <tr key={item.model} className="text-[var(--color-text)]">
                <td className="max-w-[18rem] truncate px-3 py-2">{item.model}</td>
                <td className="px-3 py-2 text-right">{item.input.toLocaleString()}</td>
                <td className="px-3 py-2 text-right">{item.output.toLocaleString()}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
