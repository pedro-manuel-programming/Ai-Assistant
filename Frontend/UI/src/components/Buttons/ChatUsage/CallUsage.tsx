import { useEffect, useMemo, useRef, useState } from "react";

interface Props { calls: Array<Record<string, unknown>> }

const tokenTotals = (call: Record<string, unknown>, input: boolean) => {
  const response = call.response as Record<string, unknown> | undefined;
  if (response?.inputTokens !== undefined || response?.outputTokens !== undefined) {
    return Number(input ? response.inputTokens : response.outputTokens) || 0;
  }
  const consumed = response?.consumed as Record<string, unknown> | undefined;
  const tokens = Array.isArray(consumed?.tokens) ? consumed.tokens as Array<Record<string, unknown>> : [];
  return tokens.filter((token) => Boolean(token.input) === input).reduce((total, token) => total + Number(token.amount || 0), 0);
};

const nativeCost = (call: Record<string, unknown>) =>
  (call.response as { reportedCost?: number } | undefined)?.reportedCost ?? null;

const formatCost = (value: number | null) => {
  if (value === null) return "-";
  if (value === 0) return "$0";
  if (Math.abs(value) < 0.001) {
    const [mantissa, exponent] = value.toExponential(2).split("e");
    return `$${mantissa}\n{power|x 10}{exponent|${Number(exponent)}}`;
  }
  return `$${value.toFixed(6)}`;
};

export default function CallUsage({ calls }: Props) {
  const chartRef = useRef<HTMLDivElement>(null);
  const [start, setStart] = useState(0);
  const orderedCalls = useMemo(() => [...calls].reverse(), [calls]);
  const maxStart = Math.max(orderedCalls.length - 10, 0);
  const visibleCalls = orderedCalls.slice(start, start + 10);

  useEffect(() => {
    setStart((current) => Math.min(current, maxStart));
  }, [maxStart]);
  useEffect(() => {
    let disposed = false;
    let chart: { setOption: (option: unknown) => void; resize: () => void; dispose: () => void } | undefined;
    let resize: (() => void) | undefined;
    const render = async () => {
      if (!chartRef.current) return;
      const echarts = await import("echarts");
      if (disposed || !chartRef.current) return;
      chart = echarts.init(chartRef.current);
      const labels = visibleCalls.map((call) => formatCost(nativeCost(call)));
      const styles = getComputedStyle(chartRef.current);
      const color = (name: string) => styles.getPropertyValue(`--${name}`).trim();
      const axisLabel = {
        color: color("quiet"), hideOverlap: false, interval: 0, margin: 10, fontSize: 12, fontWeight: 700,
        rich: {
          power: { color: color("quiet"), fontSize: 13, fontWeight: 700, lineHeight: 15 },
          exponent: { color: color("secondary"), fontSize: 10, fontWeight: 700, verticalAlign: "top", padding: [0, 0, 5, 1] },
        },
      };
      const series: Array<Record<string, unknown>> = ["Input tokens", "Output tokens", "Native cost"].map((name, index) => ({
        name, type: "bar", barMaxWidth: 28,
        data: visibleCalls.map((call) => index === 2 ? nativeCost(call) : tokenTotals(call, index === 0)),
        itemStyle: { color: [color("focus"), "#6585ce", "#d08a46"][index], borderRadius: [5, 5, 0, 0] },
        label: { show: false },
      }));
      chart.setOption({
        animation: !window.matchMedia("(prefers-reduced-motion: reduce)").matches,
        tooltip: { trigger: "axis", confine: true, backgroundColor: color("surface"), borderColor: color("line"), textStyle: { color: color("ink") } },
        legend: { textStyle: { color: color("secondary") }, itemWidth: 12, itemGap: 18 },
        grid: { left: 8, right: 8, top: 54, bottom: 48, containLabel: true },
        xAxis: { type: "category", data: labels, axisLabel, axisTick: { show: false }, axisLine: { lineStyle: { color: color("line") } } },
        yAxis: { type: "value", axisLabel, splitLine: { lineStyle: { color: color("line"), type: "dashed" } } },
        series,
      });
      resize = () => chart?.resize();
      window.addEventListener("resize", resize);
      if (disposed) window.removeEventListener("resize", resize);
    };
    void render();
    return () => { disposed = true; if (resize) window.removeEventListener("resize", resize); chart?.dispose(); };
  }, [visibleCalls]);
  return calls.length === 0 ? <p className="rounded-xl border border-[#e6dfd2] bg-[#faf8f4] p-5 text-sm text-[#83786c]">No call usage data recorded yet.</p> : (
    <div className="min-w-0">
      <div ref={chartRef} className="h-80 w-full" />
      {calls.length > 10 && (
        <div className="flex items-center justify-center gap-3 pt-2">
          <button type="button" disabled={start === 0} onClick={() => setStart((current) => Math.max(current - 1, 0))} className="rounded-lg border border-border px-3 py-1.5 text-xs text-muted-foreground transition-colors hover:bg-muted disabled:cursor-not-allowed disabled:opacity-40">
            Newer
          </button>
          <span className="text-xs text-muted-foreground">{start + 1}-{Math.min(start + 10, calls.length)} of {calls.length}</span>
          <button type="button" disabled={start === maxStart} onClick={() => setStart((current) => Math.min(current + 1, maxStart))} className="rounded-lg border border-border px-3 py-1.5 text-xs text-muted-foreground transition-colors hover:bg-muted disabled:cursor-not-allowed disabled:opacity-40">
            Older
          </button>
        </div>
      )}
    </div>
  );
}
