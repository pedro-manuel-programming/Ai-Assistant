import { BarChart3 } from "lucide-react";
import { useEffect, useState } from "react";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { useApp } from "@/logic/AppContext";
import GeneralUsage from "./GeneralUsage";
import CallUsage from "./CallUsage";

interface Props { chatId: number; chatName?: string; open: boolean; onOpenChange: (open: boolean) => void }

export default function ChatUsageDialog({ chatId, chatName, open, onOpenChange }: Props) {
  const { chatUsage } = useApp();
  const [usage, setUsage] = useState<Array<Record<string, unknown>>>([]);
  const { chatCalls } = useApp();
  const [calls, setCalls] = useState<Array<Record<string, unknown>>>([]);
  const [tab, setTab] = useState<"general" | "calls">("general");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  useEffect(() => { if (!open) return; setLoading(true); setError(""); void Promise.allSettled([chatUsage(chatId), chatCalls(chatId)]).then(([usageResult, callsResult]) => { const usageLoaded = usageResult.status === "fulfilled"; const callsLoaded = callsResult.status === "fulfilled"; if (usageLoaded) setUsage(usageResult.value); if (callsLoaded) setCalls(callsResult.value); if (!usageLoaded && !callsLoaded) setError("Unable to load usage data."); }).finally(() => setLoading(false)); }, [chatId, open]);
  return <Dialog open={open} onOpenChange={onOpenChange}><DialogContent className="max-h-[90vh] w-[min(94vw,56rem)] max-w-none border-[#e6dfd2] bg-[#fffdf8] shadow-2xl shadow-[#51483c]/15 sm:max-w-none"><DialogHeader><DialogTitle className="flex items-center gap-2"><BarChart3 className="size-5 text-[#6f5fa8]" />Usage</DialogTitle><DialogDescription>{chatName || "Chat usage"}</DialogDescription></DialogHeader>{loading ? <p className="py-10 text-center text-sm text-[#83786c]">Loading usage...</p> : error ? <p className="rounded-xl bg-red-50 p-3 text-sm text-red-700">{error}</p> : <><div className="flex border-b border-[#e6dfd2]"><button type="button" onClick={() => setTab("general")} className={`border-b-2 px-3 py-2 text-sm ${tab === "general" ? "border-[#6f5fa8] text-[#4b3f72]" : "border-transparent text-[#83786c]"}`}>General usage</button><button type="button" onClick={() => setTab("calls")} className={`border-b-2 px-3 py-2 text-sm ${tab === "calls" ? "border-[#6f5fa8] text-[#4b3f72]" : "border-transparent text-[#83786c]"}`}>Call usage</button></div>{tab === "general" ? <GeneralUsage usage={usage as any} /> : <CallUsage calls={calls} />}<p className="text-center text-xs text-[#83786c]">Input and output token totals. Tool usage is not included.</p></>}</DialogContent></Dialog>;
}
