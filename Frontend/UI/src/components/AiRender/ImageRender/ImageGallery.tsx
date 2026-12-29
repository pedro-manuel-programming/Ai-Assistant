import { useState } from "react";
import { Maximize2, X } from "lucide-react";
import ImageRender from "./ImageRender";

interface ImageGalleryProps {
  images: Array<{ url: string; title?: string; source?: string }>;
}

export default function ImageGallery({ images }: ImageGalleryProps) {
  const [galleryOpen, setGalleryOpen] = useState(false);
  const [expandedIndex, setExpandedIndex] = useState<number | null>(null);
  const previewImages = images.slice(0, 4);

  return (
    <>
      <div
        role="button"
        tabIndex={0}
        onClick={() => setGalleryOpen(true)}
        onKeyDown={(event) => { if (event.key === "Enter" || event.key === " ") setGalleryOpen(true); }}
        className="group relative my-3 grid aspect-square w-full max-w-[32rem] cursor-pointer grid-cols-2 gap-0 overflow-hidden rounded-3xl border-0 bg-transparent p-0 shadow-xl backdrop-blur-sm transition hover:scale-[1.01] hover:shadow-2xl"
        aria-label={`Open image gallery with ${images.length} images`}
      >
        {previewImages.map((image, index) => (
          <ImageRender key={`${image.url}-${index}`} url={image.url} borderless rounded={false} layout="fill" className="!my-0 size-full object-cover transition duration-500 group-hover:scale-[1.02]" />
        ))}
        <span className="pointer-events-none absolute inset-0 bg-gradient-to-br from-white/20 via-transparent to-black/25 backdrop-blur-[1px]" />
        <span className="pointer-events-none absolute inset-0 grid place-items-center">
          <span className="rounded-full border border-white/40 bg-black/45 px-4 py-2 text-sm font-semibold text-white shadow-lg backdrop-blur-md">
          {images.length} images
          </span>
        </span>
      </div>
      {galleryOpen && (
        <div className="fixed inset-0 z-50 overflow-y-auto bg-black/70 p-4 sm:p-8" role="dialog" aria-modal="true" aria-label="Image gallery">
          <div className="mx-auto max-w-5xl rounded-2xl bg-background p-4 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between gap-4">
              <h2 className="text-lg font-semibold">Images</h2>
              <button type="button" onClick={() => setGalleryOpen(false)} className="rounded-lg px-3 py-2 text-sm text-muted-foreground hover:bg-muted">Close</button>
            </div>
            <div className="grid gap-4 sm:grid-cols-2">
              {images.map((image, index) => (
                <div key={`${image.url}-full-${index}`} className="group relative overflow-hidden rounded-xl bg-muted/30">
                  <ImageRender url={image.url} title={image.title} source={image.source} borderless rounded={false} className="!my-0 max-h-[28rem] w-full object-contain" />
                  <button
                    type="button"
                    onClick={() => setExpandedIndex(index)}
                    className="absolute bottom-5 right-3 grid size-10 place-items-center rounded-xl border border-white/40 bg-black/35 text-white shadow-lg backdrop-blur-md transition hover:scale-105 hover:bg-black/55"
                    aria-label={`Expand image ${index + 1}`}
                    title="Expand image"
                  >
                    <Maximize2 className="size-4" />
                  </button>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
      {expandedIndex !== null && (
        <div className="fixed inset-0 z-[60] grid place-items-center bg-black/85 p-4" role="dialog" aria-modal="true" aria-label="Expanded image">
          <button type="button" onClick={() => setExpandedIndex(null)} className="absolute right-5 top-5 z-10 grid size-10 place-items-center rounded-xl border border-white/40 bg-black/35 text-white shadow-lg backdrop-blur-md transition hover:scale-105 hover:bg-black/55" aria-label="Close expanded image" title="Close"><X className="size-4" /></button>
          <div className="relative flex max-h-full max-w-6xl flex-col items-center gap-3">
            <ImageRender url={images[expandedIndex].url} title={images[expandedIndex].title} source={images[expandedIndex].source} className="max-h-[80vh] max-w-full object-contain" />
          </div>
        </div>
      )}
    </>
  );
}
