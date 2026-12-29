import { FlaskConical } from "lucide-react";

interface NoLabMessageProps {
  title: string;
  description: string;
}

export default function NoLabMessage({ title, description }: NoLabMessageProps) {
  return (
    <div className="welcome mx-auto flex min-h-full max-w-xl flex-col items-center justify-center py-6 text-center">
      <div className="lab-mark" aria-hidden="true"><FlaskConical className="size-8" strokeWidth={1.5} /></div>
      <h2 className="font-serif text-4xl tracking-tight text-foreground sm:text-[2.75rem] sm:leading-tight">{title}</h2>
      <p className="mt-3 text-sm leading-6 text-muted-foreground">{description}</p>
    </div>
  );
}
