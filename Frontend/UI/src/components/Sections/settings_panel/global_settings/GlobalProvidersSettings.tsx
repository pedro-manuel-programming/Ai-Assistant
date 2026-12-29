import { Check, KeyRound, LoaderCircle, LogIn, LogOut, Save, ShieldCheck } from "lucide-react";
import { useEffect, useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { useApp } from "@/logic/AppContext";
import { SectionHeader } from "./GlobalUserSettings";

export default function GlobalProvidersSettings() {
  const { providers } = useApp();
  const [apiKey, setApiKey] = useState("");
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState("");
  const [chatGptConnected, setChatGptConnected] = useState(false);
  const [chatGptEmail, setChatGptEmail] = useState("");
  const [chatGptLoading, setChatGptLoading] = useState(true);
  const [chatGptBusy, setChatGptBusy] = useState(false);
  const [chatGptError, setChatGptError] = useState("");
  const [openRouterConfigured, setOpenRouterConfigured] = useState(false);
  const [openRouterLoading, setOpenRouterLoading] = useState(true);

  const loadChatGptStatus = async () => {
    setChatGptLoading(true);
    try {
      const status = await providers.chatGptStatus();
      setChatGptConnected(status.connected);
      setChatGptEmail(status.email || "");
      setChatGptError("");
      globalThis.dispatchEvent?.(new Event("harnness-providers-changed"));
    } catch (cause) {
      setChatGptError(cause instanceof Error ? cause.message : "Unable to check ChatGPT status.");
    } finally {
      setChatGptLoading(false);
    }
  };

  const loadOpenRouterStatus = async () => {
    setOpenRouterLoading(true);
    try {
      const status = await providers.keyStatus("open_router");
      setOpenRouterConfigured(status.configured);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Unable to check OpenRouter status.");
    } finally {
      setOpenRouterLoading(false);
    }
  };

  useEffect(() => {
    void loadChatGptStatus();
    void loadOpenRouterStatus();
  }, []);

  const connectChatGpt = async () => {
    setChatGptBusy(true);
    setChatGptError("");
    try {
      const { authorizationUrl } = await providers.chatGptLogin();
      window.open(authorizationUrl, "_blank", "noopener,noreferrer");
      setChatGptError("Approve access in the new tab, then return here and refresh the status.");
    } catch (cause) {
      setChatGptError(cause instanceof Error ? cause.message : "Unable to start ChatGPT sign-in.");
    } finally {
      setChatGptBusy(false);
    }
  };

  const disconnectChatGpt = async () => {
    setChatGptBusy(true);
    setChatGptError("");
    try {
      await providers.chatGptLogout();
      setChatGptConnected(false);
      setChatGptEmail("");
      globalThis.dispatchEvent?.(new Event("harnness-providers-changed"));
    } catch (cause) {
      setChatGptError(cause instanceof Error ? cause.message : "Unable to disconnect ChatGPT.");
    } finally {
      setChatGptBusy(false);
    }
  };

  const save = async () => {
    if (!apiKey.trim()) {
      setError("Enter an OpenRouter API key before saving.");
      setSaved(false);
      return;
    }
    setSaving(true);
    setSaved(false);
    setError("");
    try {
      await providers.saveKey("open_router", apiKey.trim());
      setApiKey("");
      setOpenRouterConfigured(true);
      setSaved(true);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Unable to save the provider key.");
    } finally {
      setSaving(false);
    }
  };

  return (
    <>
      <SectionHeader
        icon={<KeyRound className="size-7" />}
        title="Providers"
        description="Connect the model providers available to your account."
      />
      <div className="grid gap-8">
      <section className="space-y-5 rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-5 shadow-sm sm:p-6">
        <div className="flex items-start gap-4">
          <div className="grid size-11 shrink-0 place-items-center rounded-2xl bg-[#f0ebff] text-[#6f5fa8]">
            <ShieldCheck className="size-5" />
          </div>
          <div>
            <h2 className="font-semibold text-[#4b3f72]">OpenRouter</h2>
            <p className="mt-1 text-sm leading-6 text-[#83786c]">
              Your key is used for your model requests and stored with your account. The current interface never displays the saved value.
            </p>
          </div>
        </div>

        <div className="space-y-2 border-t border-[#e6dfd2] pt-5">
          <label htmlFor="openrouter-api-key" className="text-sm font-medium text-[#665b50]">API key</label>
          <div className="flex flex-col gap-3 sm:flex-row">
            <Input
              id="openrouter-api-key"
              type="password"
              value={apiKey}
              onChange={(event) => { setApiKey(event.target.value); setSaved(false); setError(""); }}
              placeholder="sk-or-v1-..."
              autoComplete="new-password"
              className="h-11 rounded-xl border-[#e6dfd2] bg-[#faf8f4] focus-visible:ring-[#b9a9ef]"
            />
            <Button
              type="button"
              onClick={() => void save()}
              disabled={saving}
              className="h-11 rounded-xl bg-[#4b3f72] px-5 text-white hover:bg-[#3f345f] sm:min-w-32"
            >
              {saving ? <LoaderCircle className="size-4 animate-spin" /> : saved ? <Check className="size-4" /> : <Save className="size-4" />}
              {saving ? "Saving..." : saved ? "Saved" : openRouterConfigured ? "New key" : "Save key"}
            </Button>
          </div>
           <p className="text-xs text-[#83786c]">You can replace the key at any time.</p>
           <p className={`text-sm ${openRouterConfigured ? "text-emerald-700" : "text-[#83786c]"}`}>
             {openRouterLoading ? "Checking key status..." : openRouterConfigured ? "OpenRouter key is configured." : "No OpenRouter key configured."}
           </p>
           {error && <p role="alert" className="text-sm text-red-600">{error}</p>}
           {saved && <p className="text-sm text-emerald-700">OpenRouter key saved for this account.</p>}
         </div>
        </section>

        <section className="space-y-5 rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-5 shadow-sm sm:p-6">
         <div className="flex items-start gap-4">
           <div className="grid size-11 shrink-0 place-items-center rounded-2xl bg-[#e8f2ed] text-[#39735a]">
             <ShieldCheck className="size-5" />
           </div>
           <div>
             <h2 className="font-semibold text-[#4b3f72]">ChatGPT subscription</h2>
             <p className="mt-1 text-sm leading-6 text-[#83786c]">
               Connect your ChatGPT account to use its subscription through Harnness. No OpenAI API key is required.
             </p>
           </div>
         </div>
         <div className="flex flex-col gap-3 border-t border-[#e6dfd2] pt-5 sm:flex-row sm:items-center sm:justify-between">
           <div className="text-sm text-[#665b50]">
             {chatGptLoading ? "Checking connection..." : chatGptConnected ? `Connected${chatGptEmail ? ` as ${chatGptEmail}` : ""}.` : "Not connected."}
           </div>
           <div className="flex flex-wrap gap-3">
             <Button
               type="button"
               onClick={() => void loadChatGptStatus()}
               disabled={chatGptLoading || chatGptBusy}
               variant="outline"
               className="h-11 rounded-xl border-[#d9cfbf] text-[#665b50]"
             >
               Refresh status
             </Button>
             <Button
               type="button"
               onClick={() => void (chatGptConnected ? disconnectChatGpt() : connectChatGpt())}
               disabled={chatGptLoading || chatGptBusy}
               className="h-11 rounded-xl bg-[#39735a] px-5 text-white hover:bg-[#2e604a]"
             >
               {chatGptBusy ? <LoaderCircle className="size-4 animate-spin" /> : chatGptConnected ? <LogOut className="size-4" /> : <LogIn className="size-4" />}
               {chatGptBusy ? "Working..." : chatGptConnected ? "Disconnect" : "Connect ChatGPT"}
             </Button>
           </div>
         </div>
         {chatGptError && <p role="status" className="text-sm text-[#665b50]">{chatGptError}</p>}
        </section>
      </div>
     </>
  );
}
