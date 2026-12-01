// Sign-in page. POST /api/auth/login; "Use demo account" fills operator / microgrid123.
import { html, setHTML, $ } from "../core/dom.js";
import { icon } from "../core/icons.js";
import { api } from "../core/api.js";
import { BRAND_MARK } from "../components/shell.js";
import { VillageMap } from "../map/village-map.js";
import { DEMO_MAP } from "../map/demo.js";
import { signedIn } from "../main.js";

export default {
  title: "Sign in",
  mount(root) {
    let msg = "";
    try { msg = sessionStorage.getItem("mg.loginMsg") || ""; sessionStorage.removeItem("mg.loginMsg"); } catch {}
    setHTML(root, html`
    <div class="login">
      <div class="login__art" aria-hidden="true">
        <div data-art></div>
        <div class="login__quote"><p class="eyebrow" style="margin-bottom:8px">Sundarpur · plan view</p><p>Solar first, battery next, diesel last, and the hospital never goes dark.</p></div>
      </div>
      <div class="login__panel">
        <a class="brand" href="#/">${BRAND_MARK}<span class="brand__text"><span class="brand__name">Microgrid</span><span class="brand__sub">Power manager</span></span></a>
        <p class="plate">Operator sign-in</p>
        <h1 style="margin-top:8px">Sign in to the control room</h1>
        <form novalidate data-form>
          <div class="callout callout--signal" data-error role="alert" ${msg ? "" : "hidden"}>${icon("warning")}<span data-error-text>${msg}</span></div>
          <div class="field"><label for="lg-user">Username</label><input class="input" id="lg-user" name="username" autocomplete="username" required></div>
          <div class="field"><label for="lg-pass">Password</label>
            <div class="pw-wrap"><input class="input" id="lg-pass" name="password" type="password" autocomplete="current-password" required>
            <button class="icon-btn" type="button" data-reveal aria-label="Show password" aria-pressed="false">${icon("eye")}</button></div></div>
          <button class="btn btn--primary btn--lg btn--block" type="submit" data-submit>Sign in</button>
        </form>
        <div class="demo-box"><span>Demo account for evaluators</span><button class="btn btn--sm" type="button" data-demo>${icon("key")}Use demo account</button></div>
        <p class="muted" style="margin-top:24px;font-size:12px"><a href="#/">Back to the product page</a></p>
      </div>
    </div>`);

    const art = $("[data-art]", root);
    art.style.cssText = "position:absolute;inset:0";
    const map = new VillageMap(art, { interactive: false });
    map.setData(DEMO_MAP);
    map.setHour(19);
    map.zoomAt(1.35);

    const form = $("[data-form]", root), user = $("#lg-user", root), pass = $("#lg-pass", root);
    const err = $("[data-error]", root), errText = $("[data-error-text]", root), submit = $("[data-submit]", root);
    const showError = (t) => { errText.textContent = t; err.hidden = !t; user.setAttribute("aria-invalid", t ? "true" : "false"); pass.setAttribute("aria-invalid", t ? "true" : "false"); };
    user.focus();

    $("[data-demo]", root).addEventListener("click", () => { user.value = "operator"; pass.value = "microgrid123"; showError(""); submit.focus(); });
    $("[data-reveal]", root).addEventListener("click", (e) => {
      const b = e.currentTarget, show = pass.type === "password";
      pass.type = show ? "text" : "password";
      b.setAttribute("aria-pressed", String(show));
      b.setAttribute("aria-label", show ? "Hide password" : "Show password");
      setHTML(b, icon(show ? "eyeOff" : "eye"));
    });
    form.addEventListener("submit", async (e) => {
      e.preventDefault();
      if (!user.value.trim() || !pass.value) { showError("Enter your username and password."); return; }
      submit.disabled = true;
      setHTML(submit, html`<span class="spin"></span>Signing in`);
      try {
        const res = await api.post("/api/auth/login", { username: user.value.trim(), password: pass.value }, { quiet401: true });
        signedIn(res.user || { username: user.value.trim(), displayName: user.value.trim(), role: "Operator" });
      } catch (ex) {
        showError(ex.status === 401 ? "Wrong username or password." : ex.missing ? "Sign-in is not available on this server yet." : ex.message);
        submit.disabled = false;
        setHTML(submit, html`Sign in`);
      }
    });
  },
};
