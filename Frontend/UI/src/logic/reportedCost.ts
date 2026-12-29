export function reportedCost(value: unknown): number | null {
  if (!value || typeof value !== "object") return null;
  const usage = value as Record<string, unknown>;
  for (const key of ["cost", "total_cost", "totalCost"]) {
    const raw = usage[key];
    const amount = typeof raw === "string" ? raw.replace(/[$,\s]/g, "") : raw;
    if (typeof amount !== "number" && (typeof amount !== "string" || !amount)) continue;
    if (Number.isFinite(Number(amount))) return Number(amount);
  }
  for (const nested of Object.values(usage)) {
    const cost = reportedCost(nested);
    if (cost !== null) return cost;
  }
  return null;
}
