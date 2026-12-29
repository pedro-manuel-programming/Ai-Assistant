import { useState, type FormEvent } from "react";
import { ArrowRight, LockKeyhole, Sparkles } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { useApp } from "@/logic/AppContext";

type AuthMode = "login" | "signup";

export default function LoginPage() {
  const { authentication } = useApp();
  const [mode, setMode] = useState<AuthMode>("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setError(null);
    setIsSubmitting(true);

    try {
      const credentials = { email, password };
      if (mode === "login") {
        await authentication.login(credentials);
      } else {
        await authentication.signup(credentials);
      }
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Authentication failed.");
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <main className="flex min-h-svh items-center justify-center px-5 py-12 text-foreground">
      <section className="auth-panel grid w-full max-w-4xl overflow-hidden rounded-3xl md:grid-cols-[1.05fr_0.95fr]">
        <div className="auth-art hidden flex-col justify-between p-10 text-white md:flex">
          <div className="flex items-center gap-2 text-sm font-medium tracking-wide text-emerald-100">
            <Sparkles className="size-4" />
            Harnness
          </div>
          <div>
            <p className="mb-3 text-sm uppercase tracking-[0.2em] text-amber-200">Your workspace</p>
            <h1 className="max-w-sm font-serif text-5xl leading-tight">
              Pick up where your ideas left off.
            </h1>
          </div>
          <p className="text-sm text-emerald-100">A focused home for your labs and conversations.</p>
        </div>

        <div className="p-7 sm:p-10">
          <p className="mb-8 flex items-center gap-2 font-semibold text-accent-foreground md:hidden"><Sparkles className="size-4" />Harnness</p>
          <div className="mb-8 flex items-center gap-3">
            <div className="flex size-10 items-center justify-center rounded-xl bg-[#f2efff] text-[#4b3f72]">
              <LockKeyhole className="size-5" />
            </div>
            <div>
              <h2 className="text-xl font-semibold">{mode === "login" ? "Welcome back" : "Create your account"}</h2>
              <p className="text-sm text-[#83786c]">
                {mode === "login" ? "Sign in to continue." : "Start building your workspace."}
              </p>
            </div>
          </div>

          <form className="space-y-4" onSubmit={handleSubmit}>
            <label className="block space-y-1.5 text-sm font-medium">
              Email
              <Input
                required
                type="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                placeholder="you@example.com"
                className="h-11 rounded-xl border-[#e6dfd2] bg-white"
              />
            </label>
            <label className="block space-y-1.5 text-sm font-medium">
              Password
              <Input
                required
                minLength={8}
                type="password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                placeholder="At least 8 characters"
                className="h-11 rounded-xl border-[#e6dfd2] bg-white"
              />
            </label>

            {error && <p className="text-sm text-red-600">{error}</p>}

            <Button
              type="submit"
              disabled={isSubmitting}
              className="h-11 w-full rounded-xl bg-[#4b3f72] text-white hover:bg-[#3f345f]"
            >
              {isSubmitting ? "Please wait..." : mode === "login" ? "Sign in" : "Create account"}
              {!isSubmitting && <ArrowRight className="size-4" />}
            </Button>
          </form>

          <button
            type="button"
            className="mt-6 w-full text-center text-sm text-[#665b50] hover:text-[#4b3f72]"
            onClick={() => {
              setError(null);
              setMode(mode === "login" ? "signup" : "login");
            }}
          >
            {mode === "login" ? "Need an account? Sign up" : "Already have an account? Sign in"}
          </button>
        </div>
      </section>
    </main>
  );
}
