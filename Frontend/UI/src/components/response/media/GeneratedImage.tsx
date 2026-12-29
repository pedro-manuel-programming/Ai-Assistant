interface GeneratedImageProps {
  src: string;
  alt?: string;
}

const resolveImageUrl = (src: string) => {
  if (!src.startsWith("http://localhost:8080")) return src;
  const apiUrl = import.meta.env.VITE_API_URL || "http://localhost:8081";
  return src.replace("http://localhost:8080", apiUrl);
};

export default function GeneratedImage({ src, alt = "Generated image" }: GeneratedImageProps) {
  const [imageSource, setImageSource] = useState("");
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let objectUrl = "";
    const loadImage = async () => {
      try {
        const token = JSON.parse(globalThis.localStorage?.getItem("harnness-sdk-config") || "{}").access_token;
        const response = await fetch(resolveImageUrl(src), token ? { headers: { Authorization: `Bearer ${token}` } } : undefined);
        if (!response.ok) throw new Error(`Image request failed: ${response.status}`);
        objectUrl = URL.createObjectURL(await response.blob());
        setImageSource(objectUrl);
      } catch {
        setFailed(true);
      }
    };
    void loadImage();
    return () => { if (objectUrl) URL.revokeObjectURL(objectUrl); };
  }, [src]);

  if (failed) return <p className="mt-3 text-xs text-red-600">Unable to render generated image.</p>;
  if (!imageSource) return <p className="mt-3 text-xs text-[#83786c]">Loading image...</p>;
  return <img src={imageSource} alt={alt} className="mt-3 max-h-[32rem] max-w-full rounded-2xl border border-[#e6dfd2] object-contain shadow-sm" />;
}
import { useEffect, useState } from "react";
