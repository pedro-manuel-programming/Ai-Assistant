interface UsageRow { model?: string; tokenType?: string; tokens?: number }
interface Props { usage: UsageRow[] }

export default function GeneralUsage({ usage }: Props) {
  const input = usage.filter((item) => item.tokenType === "input").reduce((total, item) => total + Number(item.tokens || 0), 0);
  const output = usage.filter((item) => item.tokenType === "output").reduce((total, item) => total + Number(item.tokens || 0), 0);
  return <div className="grid gap-4"><div className="grid gap-3 sm:grid-cols-3"><UsageCard label="Total tokens" value={input + output} /><UsageCard label="Input tokens" value={input} /><UsageCard label="Output tokens" value={output} /></div><div className="rounded-xl border border-[#e6dfd2] bg-[#faf8f4] p-4"><p className="mb-3 text-sm font-semibold text-[#4b3f72]">Models used</p>{usage.length === 0 ? <p className="text-sm text-[#83786c]">No usage data recorded yet.</p> : <div className="space-y-2">{Array.from(new Set(usage.map((item) => item.model || "Unknown model"))).map((model) => <div key={model} className="flex items-center justify-between gap-3 text-sm"><span className="truncate text-[#665b50]">{model}</span><span className="text-xs text-[#83786c]">{usage.filter((item) => (item.model || "Unknown model") === model).reduce((total, item) => total + Number(item.tokens || 0), 0).toLocaleString()} tokens</span></div>)}</div>}</div></div>;
}

function UsageCard({ label, value }: { label: string; value: number }) { return <div className="rounded-xl border border-[#e6dfd2] bg-[#fffdf8] p-4"><p className="text-xs text-[#83786c]">{label}</p><p className="mt-1 text-xl font-semibold text-[#4b3f72]">{value.toLocaleString()}</p></div>; }
