interface UserMessageProps {
  message: string;
}

export default function UserMessage({ message }: UserMessageProps) {
  return (
    <div className="chat-question ml-auto max-w-[88%] rounded-2xl rounded-br-md bg-accent px-4 py-3 text-[15px] leading-6 whitespace-pre-wrap text-accent-foreground [overflow-wrap:anywhere] sm:max-w-[80%]">
      {message}
    </div>
  );
}
