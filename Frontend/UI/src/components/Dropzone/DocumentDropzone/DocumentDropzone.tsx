import { useEffect, useRef, useState, type ChangeEvent, type DragEvent, type RefObject, type KeyboardEvent } from "react";
import { ChevronLeft, ChevronRight, FileText, UploadCloud, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Separator } from "@/components/ui/separator";
import AttachFiles from "@/components/Buttons/AttachFiles/AttachFiles";
import SendMessage from "@/components/Buttons/SendMessage/SendMessage";
import ModelPickerBt from "@/components/Buttons/ModelPicker/ModelPickerBt";
import ReasoningEffortBt from "@/components/Buttons/ReasoningEffort/ReasoningEffortBt";
import { useApp } from "@/logic/AppContext";

interface DocumentDropzoneProps {
  files?: File[];
  onFilesChange?: (files: File[]) => void;
  message?: string;
  onMessageChange?: (message: string) => void;
  accept?: string;
  multiple?: boolean;
  compact?: boolean;
  messageInput?: boolean;
}

interface DropzoneSurfaceProps {
  inputRef: RefObject<HTMLInputElement | null>;
  messageInputRef: RefObject<HTMLTextAreaElement | null>;
  message: string;
  messageInput: boolean;
  compact: boolean;
  isDragging: boolean;
  accept: string;
  multiple: boolean;
  onMessageChange: (value: string) => void;
  onInputChange: (event: ChangeEvent<HTMLInputElement>) => void;
  onDrop: (event: DragEvent<HTMLDivElement>) => void;
  setIsDragging: (value: boolean) => void;
  onSubmit: () => void;
}

interface FilePreviewListProps {
  files: File[];
  imagePreviews: Map<string, string>;
  currentPage: number;
  maxFileOffset: number;
  onPageChange: (page: number) => void;
  onRemove: (file: File) => void;
}

const defaultAccept = ".pdf,.doc,.docx,.txt,.md,.csv,.json,.xls,.xlsx,.ppt,.pptx,image/*,audio/*,video/*";

// Converts raw byte counts into compact values for file cards.
const formatFileSize = (bytes: number) => {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
};

// Creates a stable key for a selected file and its preview URL.
const getFileKey = (file: File) => `${file.name}-${file.lastModified}`;

export default function DocumentDropzone({
  files: controlledFiles,
  onFilesChange,
  message: controlledMessage,
  onMessageChange,
  accept = defaultAccept,
  multiple = true,
  compact = false,
  messageInput = false,
}: DocumentDropzoneProps) {
  const { sendMessage } = useApp();
  const inputRef = useRef<HTMLInputElement>(null);
  const messageInputRef = useRef<HTMLTextAreaElement>(null);
  const [localFiles, setLocalFiles] = useState<File[]>([]);
  const [localMessage, setLocalMessage] = useState("");
  const [isDragging, setIsDragging] = useState(false);
  const [filePage, setFilePage] = useState(0);
  const [imagePreviews, setImagePreviews] = useState<Map<string, string>>(new Map());
  const files = controlledFiles ?? localFiles;
  const message = controlledMessage ?? localMessage;

  // Creates temporary preview URLs for image files and revokes them when the file list changes.
  useEffect(() => {
    const nextPreviews = new Map<string, string>();
    files.forEach((file) => {
      if (file.type.startsWith("image/")) nextPreviews.set(getFileKey(file), URL.createObjectURL(file));
    });
    setImagePreviews(nextPreviews);
    return () => nextPreviews.forEach((url) => URL.revokeObjectURL(url));
  }, [files]);

  // Applies the multiple-file rule and synchronizes local and parent state.
  const updateFiles = (nextFiles: File[]) => {
    const next = multiple ? nextFiles : nextFiles.slice(0, 1);
    if (controlledFiles === undefined) setLocalFiles(next);
    onFilesChange?.(next);
  };

  // Adds files from either the browser picker or a drop event.
  const addFiles = (incoming: FileList | File[]) => {
    const nextFiles = Array.from(incoming);
    updateFiles(multiple ? [...files, ...nextFiles] : nextFiles);
  };

  // Reads files selected through the hidden browser file input.
  const handleInputChange = (event: ChangeEvent<HTMLInputElement>) => {
    if (event.target.files) addFiles(event.target.files);
    event.target.value = "";
  };

  // Accepts files dropped onto the message composer.
  const handleDrop = (event: DragEvent<HTMLDivElement>) => {
    event.preventDefault();
    setIsDragging(false);
    if (event.dataTransfer.files.length > 0) addFiles(event.dataTransfer.files);
  };

  // Updates message state and grows the textarea until its scroll limit.
  const handleMessageChange = (value: string) => {
    if (controlledMessage === undefined) setLocalMessage(value);
    onMessageChange?.(value);
    const element = messageInputRef.current;
    if (!element) return;
    element.style.height = "auto";
    element.style.height = `${Math.min(element.scrollHeight, 160)}px`;
    element.style.overflowY = element.scrollHeight > 160 ? "auto" : "hidden";
  };

  const maxFileOffset = Math.max(files.length - 2, 0);
  const currentPage = Math.min(filePage, maxFileOffset);

  return (
    <div className={`relative w-full ${messageInput ? "composer" : ""}`}>
      <DropzoneSurface
        inputRef={inputRef}
        messageInputRef={messageInputRef}
        message={message}
        messageInput={messageInput}
        compact={compact}
        isDragging={isDragging}
        accept={accept}
        multiple={multiple}
        onMessageChange={handleMessageChange}
        onInputChange={handleInputChange}
        onDrop={handleDrop}
        setIsDragging={setIsDragging}
        onSubmit={() => void sendMessage()}
      />

      {messageInput && (
        <>
          <Separator className="bg-border" />
          <div className="flex items-center justify-between gap-2 rounded-b-[inherit] p-2">
            <div className="flex min-w-0 items-center gap-1 [&>button:last-child]:min-w-0 [&>button:last-child]:shrink">
              <AttachFiles onClick={() => inputRef.current?.click()} />
              <ModelPickerBt />
              <ReasoningEffortBt />
            </div>
            <SendMessage />
          </div>
        </>
      )}

      {files.length > 0 && (
        <FilePreviewList
          files={files}
          imagePreviews={imagePreviews}
          currentPage={currentPage}
          maxFileOffset={maxFileOffset}
          onPageChange={setFilePage}
          onRemove={(file) => updateFiles(files.filter((current) => current !== file))}
        />
      )}
    </div>
  );
}

function DropzoneSurface({
  inputRef,
  messageInputRef,
  message,
  messageInput,
  compact,
  isDragging,
  accept,
  multiple,
  onMessageChange,
  onInputChange,
  onDrop,
  setIsDragging,
  onSubmit,
}: DropzoneSurfaceProps) {
  return (
    <div
      onDragOver={(event) => {
        event.preventDefault();
        setIsDragging(true);
      }}
      onDragLeave={() => setIsDragging(false)}
      onDrop={onDrop}
      className={`flex items-center justify-center text-center transition-colors ${messageInput ? "rounded-t-[inherit] p-3" : `flex-col rounded-2xl border-2 border-dashed ${compact ? "min-h-24 p-4" : "min-h-36 p-6"}`} ${
        isDragging
          ? "border-[#8b7ac7] bg-[#f2efff]"
          : messageInput ? "bg-transparent" : "border-border bg-muted hover:border-ring hover:bg-accent"
      }`}
    >
      {messageInput ? (
        <textarea
          ref={messageInputRef}
          rows={1}
          value={message}
          onChange={(event) => onMessageChange(event.target.value)}
          onKeyDown={(event: KeyboardEvent<HTMLTextAreaElement>) => {
            if (event.key === "Enter" && !event.shiftKey) {
              event.preventDefault();
              onSubmit();
            }
          }}
          placeholder={isDragging ? "Drop your document here" : "Write a message or drop a document..."}
          aria-label="Message"
          className="chat-input min-h-10 max-h-40 min-w-0 flex-1 resize-none overflow-y-hidden border-0 bg-transparent px-1 py-2 text-base leading-6 text-foreground outline-none"
        />
      ) : (
        <>
          <UploadCloud className="mb-3 size-7 text-[#6f5fa8]" />
          <p className="text-sm font-medium text-[#4b3f72]">Drop documents here</p>
          <p className="mt-1 text-xs text-[#83786c]">or choose files from your device</p>
          <Button
            type="button"
            variant="outline"
            className="mt-4 rounded-xl border-[#e6dfd2] bg-[#fffdf8] text-[#665b50] hover:border-[#c7b7ff] hover:bg-[#f2efff]"
            onClick={() => inputRef.current?.click()}
          >
            Browse files
          </Button>
        </>
      )}
      <input ref={inputRef} type="file" accept={accept} multiple={multiple} className="hidden" onChange={onInputChange} />
    </div>
  );
}

function FilePreviewList({ files, imagePreviews, currentPage, maxFileOffset, onPageChange, onRemove }: FilePreviewListProps) {
  const visibleFiles = files.slice(currentPage, currentPage + 2);

  return (
    <div className="absolute bottom-[calc(100%+0.5rem)] right-0 z-10 w-1/2 min-w-0">
      {files.length > 2 && (
        <button type="button" aria-label="Scroll documents left" className="absolute top-1/2 left-[-0.75rem] z-20 flex size-7 -translate-y-1/2 items-center justify-center rounded-full border border-[#ded5c8] bg-[#fffdf8]/95 text-[#665b50] shadow-md hover:bg-[#f2efff]" onClick={() => onPageChange(Math.min(currentPage + 1, maxFileOffset))}>
          <ChevronLeft className="size-4" />
        </button>
      )}
      <div dir="rtl" className="grid grid-cols-2 gap-2 px-1">
        {visibleFiles.map((file) => <FileCard key={getFileKey(file)} file={file} preview={imagePreviews.get(getFileKey(file))} onRemove={onRemove} />)}
      </div>
      {files.length > 2 && (
        <button type="button" aria-label="Scroll documents right" className="absolute top-1/2 right-[-0.75rem] z-20 flex size-7 -translate-y-1/2 items-center justify-center rounded-full border border-[#ded5c8] bg-[#fffdf8]/95 text-[#665b50] shadow-md hover:bg-[#f2efff]" onClick={() => onPageChange(Math.max(currentPage - 1, 0))}>
          <ChevronRight className="size-4" />
        </button>
      )}
    </div>
  );
}

function FileCard({ file, preview, onRemove }: { file: File; preview?: string; onRemove: (file: File) => void }) {
  return (
    <div dir="ltr" className="flex min-w-0 items-center gap-2 rounded-2xl border border-[#ded5c8] bg-[#fffdf8] px-3 py-3 shadow-lg shadow-[#51483c]/10 transition-all duration-200 hover:-translate-y-0.5 hover:border-[#c7b7ff] hover:bg-[#fdfbff] hover:shadow-xl">
      {preview ? <img src={preview} alt="" className="size-8 shrink-0 rounded-lg object-cover" /> : <div className="flex size-8 shrink-0 items-center justify-center rounded-lg bg-[#f2efff] text-[#6f5fa8]"><FileText className="size-4" /></div>}
      <div className="min-w-0 flex-1"><p className="truncate text-sm font-medium text-[#4b3f72]">{file.name}</p><p className="text-xs text-[#83786c]">{formatFileSize(file.size)}</p></div>
      <button type="button" aria-label={`Remove ${file.name}`} className="rounded-md p-1 text-[#83786c] hover:bg-[#f2efff] hover:text-[#4b3f72]" onClick={() => onRemove(file)}><X className="size-4" /></button>
    </div>
  );
}
