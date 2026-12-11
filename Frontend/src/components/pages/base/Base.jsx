import { useEffect, useState } from "react";
import { createHarnnessClient } from "@harnness/sdk-vite-jsx";
import { LocalData } from "../../../logic/LocalData.js";
import { UserData } from "../../../logic/UserData.js";
import LeftBlock from "../../blocks/left_block/LeftBlock.jsx";
import MainBlock from "../../blocks/main_block/MainBlock.jsx";
import RightBlock from "../../blocks/right_block/RightBlock.jsx";
import ThemeWave from "../../animation/ThemeWave.jsx";

const defaultBaseUrl = "http://localhost:8081";
export default function Base() {
  const [theme, setTheme] = useState(() => globalThis.localStorage?.getItem("harnness-theme") || "dark");
  const [themeWave, setThemeWave] = useState(null);
  const [context] = useState(() => {
    const userData = new UserData();
    return {
      api: createHarnnessClient({
        baseUrl: defaultBaseUrl,
        email: userData.email
      }),
      userData,
      localData: new LocalData({
        currentUserId: userData.userId,
        currentUserEmail: userData.email,
        currentModel: null
      })
    };
  });

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
    globalThis.localStorage?.setItem("harnness-theme", theme);
  }, [theme]);

  const changeTheme = nextTheme => {
    setTheme(nextTheme);
    setThemeWave({ id: Date.now(), theme: nextTheme });
  };

  return (
    <main className="shell flex w-screen h-screen">
      <LeftBlock api={context.api} userData={context.userData} localData={context.localData} theme={theme} onThemeChange={changeTheme} />
      <MainBlock api={context.api} userData={context.userData} localData={context.localData} />
      <RightBlock />
      {themeWave && <ThemeWave key={themeWave.id} theme={themeWave.theme} onDone={() => setThemeWave(null)} />}
    </main>
  );
}
