/* 갤럭시 홈 화면 앱(android/ 의 Desk.java) 안에서만 하는 일. 바깥에서는 homeApp 이 null 이다.
   window.GyomuHome 에 있는 것은 Desk.java 의 Bridge 와 짝이다. 결석계 틀(iframe)에서도 불러 쓴다. */
export const homeApp = window.GyomuHome || null;

/* 앱 안에서는 만든 파일(blob)을 브라우저가 내려받지 못하므로 가로채어 앱에 넘긴다 */
if (homeApp) document.addEventListener("click", async (e) => {
  const a = e.target.closest && e.target.closest("a[download]");
  if (!a || !a.href.startsWith("blob:")) return;
  e.preventDefault();
  const name = a.download, blob = await (await fetch(a.href)).blob();
  const r = new FileReader();
  r.onload = () => homeApp.save(name, String(r.result).split(",")[1] || "");
  r.readAsDataURL(blob);
}, true);
