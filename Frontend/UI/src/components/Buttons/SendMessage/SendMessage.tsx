import { LoaderCircle, Send } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useState } from "react";
import { useApp } from "@/logic/AppContext";
import { useChat } from "@/logic/ChatContext";

export default function SendMessage() {
  const { sendMessage } = useApp();
  const { isResponding } = useChat();
  const [error, setError] = useState("");

  const handleSendMessage = async () => {
    try {
      setError("");
      const response = await sendMessage();
      console.log("Harnness response:", response);
    } catch (error) {
      console.error("Unable to send message:", error);
      setError(error instanceof Error ? error.message : "Unable to send message.");
    }
  };

  return (
    <div className="relative">
      {error && <p className="absolute right-0 bottom-full mb-2 w-64 rounded-lg bg-red-50 p-2 text-xs text-red-700 shadow-sm">{error}</p>}
      <Button type="button" size="icon-lg" disabled={isResponding} aria-label={isResponding ? "Waiting for response" : "Send message"} className="rounded-xl bg-[#4b3f72] text-white hover:bg-[#3f345f] disabled:cursor-wait disabled:opacity-70" onClick={handleSendMessage}>
        {isResponding ? <LoaderCircle className="size-4 animate-spin" /> : <Send className="size-4" />}
      </Button>
    </div>
  );
}
