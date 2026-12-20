import { useEffect, useState } from "react";
import { createHarnnessClient } from "@harnness/sdk-vite-jsx";
import { LocalData } from "../../../logic/LocalData.js";
import { UserData } from "../../../logic/UserData.js";
import LeftSection from "../../sections/left_section/LeftSection.jsx";
import MainSection from "../../sections/main_section/main_section/MainSection.jsx";
import RightSection from "../../sections/right_section/RightSection.jsx";
import ThemeWave from "../../animation/theme_wave/ThemeWave.jsx";
import NotificationCenter from "../../notifications/notification_center/NotificationCenter.jsx";
import AuthScreen from "../../auth/AuthScreen.jsx";

const defaultBaseUrl = "http://localhost:8081";
export default function Base() {
  const [theme, setTheme] = useState(
    () => globalThis.localStorage?.getItem("harnness-theme") || "dark",
  );
  const [themeWave, setThemeWave] = useState(null);
  const [notifications, setNotifications] = useState([]);
  const [context] = useState(() => {
    const api = createHarnnessClient({ baseUrl: defaultBaseUrl });
    const identity = api.auth.getIdentity();
    if (identity?.email) api.client.setEmail(identity.email);
    const userData = new UserData({ userId: identity?.id ?? 0, email: identity?.email ?? "" });
    if (identity) userData.setIdentity(identity.id, identity.email);
    return {
      api,
      userData,
      localData: new LocalData({
        currentUserId: userData.userId,
        currentUserEmail: userData.email,
        currentModel: null,
      }),
    };
  });
  const [authenticated, setAuthenticated] = useState(() => Boolean(context.api.auth.getIdentity()));

  const handleAuthenticated = (tokens) => {
    const identity = context.api.auth.getIdentity();
    context.userData.setIdentity(identity.id, identity.email);
    context.localData.setCurrentUserLab(null);
    context.localData.setCurrentUserId(identity.id, identity.email);
    setAuthenticated(Boolean(tokens));
  };

  const logout = () => {
    context.api.auth.logout();
    context.userData.setIdentity(0, "");
    context.localData.setCurrentUserLab(null);
    setAuthenticated(false);
  };

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
    globalThis.localStorage?.setItem("harnness-theme", theme);
  }, [theme]);

  useEffect(() => {
    const handleAuthChange = (event) => setAuthenticated(Boolean(event.detail?.authenticated));
    globalThis.addEventListener?.("harnness-auth-changed", handleAuthChange);
    return () => globalThis.removeEventListener?.("harnness-auth-changed", handleAuthChange);
  }, []);

  useEffect(() => {
    if (!authenticated) return undefined;
    const unsubscribe = context.api.users.subscribeToNotifications(
      context.userData.userId,
      {
        onMessage: (notification) => {
          let message = notification.message;
          let parsedMessage;
          try {
            parsedMessage = JSON.parse(message);
            message = parsedMessage.message || message;
          } catch {
            // Plain-text notifications do not need decoding.
          }
          const options = (notification.options || parsedMessage?.options || []).map((option) => {
            const label = typeof option === "string" ? option : option.label;
            const urlSolution = typeof option === "object" && option.url
              ? new URL(option.url, window.location.origin).searchParams.get("solution")
              : null;
            const solution = urlSolution || (label?.toLowerCase().includes("not") || label?.toLowerCase() === "deny"
              ? "deny"
              : label?.toLowerCase());
            return {
              ...(typeof option === "object" ? option : {}),
              label,
              solution,
              method: option.method || "POST",
              url: option.url || `/users/${context.userData.userId}/notifications/${notification.notificationId}/solve?solution=${encodeURIComponent(solution)}`,
            };
          });
           const nextNotification = {
             ...notification,
             message: notification.progress && notification.progressPercent != null
               ? `${notification.progressPercent}% - ${message}`
               : message,
            options,
            receivedAt: Date.now(),
          };
           setNotifications((current) => {
             const index = current.findIndex((item) => item.notificationId === nextNotification.notificationId);
             if (index < 0) return [...current, nextNotification];
             if (!nextNotification.progress) return current;
             const updated = [...current];
             updated[index] = { ...updated[index], ...nextNotification };
             return updated;
           });
        },
        onError: (error) =>
          console.warn("Notification subscription unavailable", error),
      },
    );

    return unsubscribe;
  }, [authenticated, context]);

  const changeTheme = (nextTheme) => {
    setTheme(nextTheme);
    setThemeWave({ id: Date.now(), theme: nextTheme });
  };

  if (!authenticated) return <AuthScreen api={context.api} theme={theme} onAuthenticated={handleAuthenticated} />;

  return (
    <main className="shell flex w-screen h-screen">
      <LeftSection
        api={context.api}
        userData={context.userData}
        localData={context.localData}
        theme={theme}
        onThemeChange={changeTheme}
        notifications={notifications}
        onNotificationSolved={(notificationId) =>
          setNotifications((current) =>
            current.filter(
              (notification) => notification.notificationId !== notificationId,
            ),
          )
        }
        onLogout={logout}
      />
      <NotificationCenter
        api={context.api}
        userId={context.userData.userId}
        notifications={notifications}
        onSolved={(notificationId) =>
          setNotifications((current) =>
            current.filter(
              (notification) => notification.notificationId !== notificationId,
            ),
          )
        }
      />
      <MainSection
        api={context.api}
        userData={context.userData}
        localData={context.localData}
      />
      <RightSection />
      {themeWave && (
        <ThemeWave
          key={themeWave.id}
          theme={themeWave.theme}
          onDone={() => setThemeWave(null)}
        />
      )}
    </main>
  );
}
