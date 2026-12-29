import { Network } from "lucide-react";
import { Anthropic, DeepSeek, Gemini, Google, HuggingFace, Meta, Mistral, OpenAI, OpenRouter, Perplexity, Qwen, XAI } from "@lobehub/icons";

interface ProviderIconProps {
  provider?: string;
  broker?: string;
  size?: "sm" | "md";
}

const providerName = (provider?: string) => {
  const key = providerKey(provider);
  if (key === "openai") return "OpenAI";
  if (key === "openrouter") return "OpenRouter";
  if (key === "anthropic") return "Anthropic";
  if (key === "google") return "Google";
  if (key === "meta") return "Meta";
  if (key === "mistral") return "Mistral";
  if (key === "deepseek") return "DeepSeek";
  if (key === "qwen") return "Qwen";
  if (key === "perplexity") return "Perplexity";
  if (key === "xai") return "xAI";
  if (key === "huggingface") return "Hugging Face";
  return provider || "Unknown provider";
};

const providerKey = (provider?: string) => {
  const value = (provider || "").toLowerCase();
  if (value.includes("open_router") || value.includes("openrouter")) return "openrouter";
  if (value.includes("openai") || value.includes("chatgpt")) return "openai";
  if (value.includes("anthropic") || value.includes("claude")) return "anthropic";
  if (value.includes("google") || value.includes("gemini")) return "google";
  if (value.includes("meta") || value.includes("llama")) return "meta";
  if (value.includes("mistral")) return "mistral";
  if (value.includes("deepseek")) return "deepseek";
  if (value.includes("qwen")) return "qwen";
  if (value.includes("perplexity")) return "perplexity";
  if (value.includes("x-ai") || value.includes("xai")) return "xai";
  if (value.includes("huggingface") || value.includes("hugging-face")) return "huggingface";
  return value;
};

export default function ProviderIcon({ provider, broker, size = "md" }: ProviderIconProps) {
  const label = providerName(provider);
  const brokerKey = providerKey(broker);
  const detectedKey = providerKey(provider);
  const knownBrand = ["openai", "openrouter", "anthropic", "google", "meta", "mistral", "deepseek", "qwen", "perplexity", "xai", "huggingface"];
  const key = knownBrand.includes(detectedKey)
    ? detectedKey
    : brokerKey === "openai" || brokerKey === "openrouter" ? brokerKey : detectedKey;
  const sizeClass = size === "sm" ? "size-6" : "size-7";
  const iconClass = size === "sm" ? "size-3.5" : "size-4";
  const iconSize = size === "sm" ? 16 : 18;
  const brandIcon = key === "openai" ? <OpenAI size={iconSize} />
    : key === "openrouter" ? <OpenRouter size={iconSize} />
      : key === "anthropic" ? <Anthropic size={iconSize} />
        : key === "google" ? <Google size={iconSize} />
          : key === "meta" ? <Meta size={iconSize} />
            : key === "mistral" ? <Mistral size={iconSize} />
              : key === "deepseek" ? <DeepSeek size={iconSize} />
                : key === "qwen" ? <Qwen size={iconSize} />
                  : key === "perplexity" ? <Perplexity size={iconSize} />
                    : key === "xai" ? <XAI size={iconSize} />
                      : key === "huggingface" ? <HuggingFace size={iconSize} />
                        : <Network className={iconClass} strokeWidth={2.2} />;

  return (
    <span
      title={label}
      aria-label={`${label}${broker ? ` via ${providerName(broker)}` : ""}`}
      role="img"
      className={`relative grid ${sizeClass} shrink-0 place-items-center rounded-lg border ${
        key === "openai"
          ? "border-[#c9c9c9] bg-[#202020] text-white"
          : key === "openrouter"
            ? "border-[#1f1f1f] bg-[#111111] text-white"
            : key === "anthropic"
              ? "border-[#e8b28d] bg-[#fff0e7] text-[#c45b2c]"
              : key === "google"
                ? "border-[#b9d3ff] bg-[#edf4ff] text-[#4285f4]"
                : key === "meta"
                  ? "border-[#a9cfff] bg-[#edf6ff] text-[#1877f2]"
                  : key === "mistral"
                    ? "border-[#ffc58a] bg-[#fff4e8] text-[#e66b00]"
                    : key === "deepseek"
                      ? "border-[#b7c5ff] bg-[#eef1ff] text-[#4664e8]"
                      : key === "qwen"
                        ? "border-[#c9c3ff] bg-[#f2f0ff] text-[#615ced]"
                        : key === "perplexity"
                          ? "border-[#a9e3e8] bg-[#ecfbfc] text-[#1595a2]"
                          : key === "xai"
                            ? "border-[#c8c8c8] bg-[#f2f2f2] text-[#4b4b4b]"
                            : key === "huggingface"
                              ? "border-[#f2d47a] bg-[#fff8dd] text-[#b77b00]"
                            : "border-[#e6dfd2] bg-[#faf8f4] text-[#83786c]"
      }`}
    >
      {brandIcon}
      {broker && (brokerKey === "openrouter" || brokerKey === "openai") && (
        <span className="absolute -bottom-1 -right-1 grid size-3.5 place-items-center rounded-full border border-white bg-[#111111] text-white shadow-sm" title={providerName(broker)}>
          {brokerKey === "openrouter" ? <OpenRouter size={9} /> : <OpenAI size={9} />}
        </span>
      )}
    </span>
  );
}
