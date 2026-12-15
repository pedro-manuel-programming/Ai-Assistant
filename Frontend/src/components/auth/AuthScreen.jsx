import { useEffect, useRef, useState } from "react";
import { LuArrowRight } from "react-icons/lu";

let googleScriptPromise;

const loadGoogleIdentity = () => {
  if (window.google?.accounts?.id) return Promise.resolve(window.google.accounts.id);
  googleScriptPromise ??= new Promise((resolve, reject) => {
    const script = document.createElement("script");
    script.src = "https://accounts.google.com/gsi/client";
    script.async = true;
    script.onload = () => resolve(window.google.accounts.id);
    script.onerror = () => reject(new Error("Google sign-in could not load."));
    document.head.appendChild(script);
  });
  return googleScriptPromise;
};

export default function AuthScreen({ api, theme, onAuthenticated }) {
  const [mode, setMode] = useState("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const googleButtonRef = useRef(null);
  const authenticatedRef = useRef(onAuthenticated);
  authenticatedRef.current = onAuthenticated;

  useEffect(() => {
    const clientId = import.meta.env.VITE_GOOGLE_CLIENT_ID;
    if (!clientId) return undefined;

    let active = true;
    loadGoogleIdentity().then((googleId) => {
      if (!active || !googleButtonRef.current) return;
      googleId.initialize({
        client_id: clientId,
        callback: async ({ credential }) => {
          setBusy(true);
          setError("");
          try {
            const tokens = await api.auth.google(credential);
            authenticatedRef.current(tokens);
          } catch (cause) {
            setError(cause.message || "Google authentication failed");
          } finally {
            setBusy(false);
          }
        },
        use_fedcm_for_button: true,
      });
      googleButtonRef.current.replaceChildren();
      googleId.renderButton(googleButtonRef.current, {
        theme: theme === "light" ? "outline" : "filled_black",
        size: "large",
        shape: "pill",
        logo_alignment: "center",
        width: Math.min(356, googleButtonRef.current.clientWidth || 356),
        text: "continue_with",
      });
    }).catch((cause) => {
      if (active) setError(cause.message);
    });

    return () => {
      active = false;
    };
  }, [api, theme]);

  const submit = async (event) => {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const tokens = mode === "login"
        ? await api.auth.login({ email, password })
        : await api.auth.register({ email, password });
      onAuthenticated(tokens);
    } catch (cause) {
      setError(cause.message || "Unable to authenticate");
    } finally {
      setBusy(false);
    }
  };

  return (
    <main className="auth-screen">
      <section className="auth-card">
        <span className="left-block-kicker">Harnness</span>
        <h1>{mode === "login" ? "Welcome back" : "Create your account"}</h1>
        <p className="auth-lead">Sign in to continue to your workspace.</p>
        <div className="auth-divider"><span>or use email</span></div>
        <form className="auth-form" onSubmit={submit}>
          <label>Email<input type="email" value={email} onChange={(event) => setEmail(event.target.value)} required /></label>
          <label>Password<input type="password" value={password} onChange={(event) => setPassword(event.target.value)} minLength={8} required /></label>
          {error && <p className="auth-error">{error}</p>}
          <button type="submit" className="auth-submit" disabled={busy}>
            {busy ? "Working..." : mode === "login" ? "Sign in" : "Create account"}
            <LuArrowRight aria-hidden="true" />
          </button>
        </form>
        <button type="button" className="auth-mode-button" onClick={() => setMode(mode === "login" ? "register" : "login")}>
          {mode === "login" ? "Create an account" : "I already have an account"}
        </button>
        <div ref={googleButtonRef} className="auth-google-container" />
      </section>
    </main>
  );
}
