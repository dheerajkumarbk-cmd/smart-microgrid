// Floating assistant: launcher button + chat popover.
// Replies are rendered as SAFE text: escaped first, then only paragraphs,
// bullet lists and **bold** are turned into markup.
// Voice: click-to-speak with the Web Speech API (en-IN) and optional read-aloud.
import { html, raw, esc, setHTML, fromHTML, on, $ } from "../core/dom.js";
import { icon } from "../core/icons.js";
import { store } from "../core/store.js";
import { api } from "../core/api.js";

const SUGGESTIONS = ["Why was the factory cut?", "What should I do before sunset?", "Explain the Monte Carlo results"];
const SPEAK_KEY = "mg.speak";
let instance = null;

/** Convert a plain-text reply to safe HTML (paragraphs, lists, bold). */
export function renderReply(text) {
  const blocks = String(text || "").replace(/\r/g, "").split(/\n{2,}/);
  const out = blocks.map((block) => {
    const lines = block.split("\n").filter((l) => l.trim());
    const isList = lines.length && lines.every((l) => /^\s*([-*•]|\d+[.)])\s+/.test(l));
    const fmt = (s) => esc(s).replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>");
    if (isList) return "<ul>" + lines.map((l) => "<li>" + fmt(l.replace(/^\s*([-*•]|\d+[.)])\s+/, "")) + "</li>").join("") + "</ul>";
    return "<p>" + lines.map(fmt).join("<br>") + "</p>";
  });
  return raw(out.join(""));
}

export function toggleAssistant(force) {
  if (instance) instance.toggle(force);
}

export function mountAssistant() {
  const history = [];   // { role: "user"|"assistant", text }
  let open = false, busy = false, listening = false, recog = null;
  let speak = false;
  try { speak = localStorage.getItem(SPEAK_KEY) === "1"; } catch {}

  const launcher = fromHTML(html`<button class="asst-launch" type="button" aria-expanded="false" aria-controls="asst" id="tour-assistant">${icon("chat")}<span>Ask the grid</span></button>`);
  const panel = fromHTML(html`
    <section class="asst" id="asst" role="dialog" aria-label="Grid assistant" hidden>
      <header class="asst__head">
        <div class="asst__title"><strong>Grid assistant</strong><span data-model>Grounded in live grid data</span></div>
        <div class="row">
          <button class="icon-btn" type="button" data-a="speak" aria-pressed="${speak}" aria-label="Read replies aloud" title="Read replies aloud">${icon("speaker")}</button>
          <button class="icon-btn" type="button" data-a="clear" aria-label="Clear conversation" title="Clear conversation">${icon("reset")}</button>
          <button class="icon-btn" type="button" data-a="close" aria-label="Close assistant">${icon("close")}</button>
        </div>
      </header>
      <div class="asst__log" data-log aria-live="polite"></div>
      <div>
        <div class="asst__status" data-status></div>
        <form class="asst__form" data-form>
          <button class="icon-btn mic" type="button" data-a="mic" aria-label="Speak your question" title="Click to speak">${icon("mic")}</button>
          <textarea rows="1" placeholder="Ask about this grid..." aria-label="Message" data-input></textarea>
          <button class="icon-btn" type="submit" aria-label="Send" title="Send (Enter)" style="background:var(--ink);color:var(--paper)">${icon("send")}</button>
        </form>
      </div>
    </section>`);
  document.body.append(panel, launcher);
  const log = $("[data-log]", panel), input = $("[data-input]", panel), status = $("[data-status]", panel);

  function setStatus(t) { status.textContent = t || ""; }

  function renderIntro() {
    const st = store.get("assistant");
    const err = store.get("errors").assistant;
    if (history.length) return;
    if (st && st.configured === false) {
      setHTML(log, html`<div class="asst__intro">
        <p class="eyebrow">Setup needed</p>
        <h4>The assistant needs a Gemini API key.</h4>
        <p class="ink2" style="font-size:13px">Add <span class="mono">GEMINI_API_KEY=...</span> to <span class="mono">config/gemini.properties</span> on the server. No restart is needed; the key never reaches the browser.</p>
      </div>`);
      return;
    }
    setHTML(log, html`<div class="asst__intro">
      <p class="eyebrow">Ask in plain English</p>
      <h4>Questions about this grid, answered from its live data.</h4>
      ${err ? html`<p class="callout callout--signal" style="font-size:12px">Assistant status unknown: ${err}</p>` : ""}
      <div class="asst__suggest">${SUGGESTIONS.map((s) => html`<button type="button" data-suggest="${s}">${icon("arrowRight")}${s}</button>`)}</div>
    </div>`);
    const model = $("[data-model]", panel);
    model.textContent = st && st.model ? "Grounded · " + st.model : "Grounded in live grid data";
  }

  function addMessage(role, text, meta) {
    if (!history.length && role === "user") setHTML(log, html``);
    const el = document.createElement("div");
    el.className = "msg " + (role === "user" ? "msg--user" : role === "error" ? "msg--bot msg--err" : "msg--bot");
    setHTML(el, role === "user" ? html`${text}` : html`${renderReply(text)}${meta ? html`<div class="msg__meta">${meta}</div>` : ""}`);
    log.appendChild(el);
    log.scrollTop = log.scrollHeight;
  }

  async function send(text) {
    text = String(text || "").trim();
    if (!text || busy) return;
    busy = true;
    addMessage("user", text);
    input.value = ""; autosize();
    const typing = fromHTML(html`<div class="typing" aria-label="Assistant is typing"><i></i><i></i><i></i></div>`);
    log.appendChild(typing); log.scrollTop = log.scrollHeight;
    try {
      const res = await api.post("/api/assistant/chat", { message: text, history: history.slice(-12) });
      history.push({ role: "user", text });
      if (res && res.reply) {
        history.push({ role: "assistant", text: res.reply });
        addMessage("assistant", res.reply, (res.grounded ? "Grounded in live data" : "General answer") + (res.model ? " · " + res.model : ""));
        if (speak) say(res.reply);
      } else {
        addMessage("error", (res && res.error) || "The assistant did not return an answer.");
      }
    } catch (e) {
      addMessage("error", e.missing ? "The assistant is not available on this server yet." : e.message);
    } finally {
      typing.remove();
      busy = false;
    }
  }

  function say(text) {
    if (!("speechSynthesis" in window)) return;
    window.speechSynthesis.cancel();
    const u = new SpeechSynthesisUtterance(String(text).replace(/\*\*/g, "").replace(/^\s*[-*]\s+/gm, ""));
    u.lang = "en-IN";
    const v = window.speechSynthesis.getVoices().find((x) => x.lang === "en-IN") || null;
    if (v) u.voice = v;
    window.speechSynthesis.speak(u);
  }

  function startListening() {
    const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
    const mic = $('[data-a="mic"]', panel);
    if (!SR) { setStatus("Voice input is not supported in this browser. Try Chrome or Edge."); return; }
    if (listening) { recog && recog.stop(); return; }
    recog = new SR();
    recog.lang = "en-IN";
    recog.interimResults = true;
    recog.maxAlternatives = 1;
    recog.onstart = () => { listening = true; mic.classList.add("is-listening"); mic.setAttribute("aria-label", "Stop listening"); setStatus("Listening... speak now"); };
    recog.onresult = (ev) => {
      let t = "";
      for (let i = 0; i < ev.results.length; i++) t += ev.results[i][0].transcript;
      input.value = t; autosize();
      if (ev.results[ev.results.length - 1].isFinal) { setStatus(""); send(t); }
    };
    recog.onerror = (ev) => setStatus(ev.error === "not-allowed" ? "Microphone permission was denied." : ev.error === "no-speech" ? "Did not hear anything. Try again." : "Voice input error: " + ev.error);
    recog.onend = () => { listening = false; mic.classList.remove("is-listening"); mic.setAttribute("aria-label", "Speak your question"); if (status.textContent.startsWith("Listening")) setStatus(""); };
    try { recog.start(); } catch (e) { setStatus("Could not start the microphone."); }
  }

  function autosize() { input.style.height = "38px"; input.style.height = Math.min(120, input.scrollHeight) + "px"; }

  function toggle(force) {
    open = force === undefined ? !open : !!force;
    panel.hidden = !open;
    launcher.setAttribute("aria-expanded", String(open));
    if (open) { renderIntro(); setTimeout(() => input.focus(), 30); }
    else if (recog && listening) recog.stop();
  }

  launcher.addEventListener("click", () => toggle());
  on(panel, "click", "[data-a]", (e, el) => {
    const a = el.dataset.a;
    if (a === "close") { toggle(false); launcher.focus(); }
    else if (a === "clear") { history.length = 0; setHTML(log, html``); renderIntro(); }
    else if (a === "mic") startListening();
    else if (a === "speak") {
      speak = !speak; el.setAttribute("aria-pressed", String(speak));
      try { localStorage.setItem(SPEAK_KEY, speak ? "1" : "0"); } catch {}
      setStatus(speak ? ("speechSynthesis" in window ? "Replies will be read aloud." : "Read-aloud is not supported in this browser.") : "Read-aloud off.");
      if (!speak && "speechSynthesis" in window) window.speechSynthesis.cancel();
    }
  });
  on(panel, "click", "[data-suggest]", (e, el) => send(el.dataset.suggest));
  $("[data-form]", panel).addEventListener("submit", (e) => { e.preventDefault(); send(input.value); });
  input.addEventListener("keydown", (e) => { if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); send(input.value); } if (e.key === "Escape") toggle(false); });
  input.addEventListener("input", autosize);
  const unsub = store.on("assistant", renderIntro);

  instance = {
    toggle,
    destroy() { unsub(); panel.remove(); launcher.remove(); if ("speechSynthesis" in window) window.speechSynthesis.cancel(); instance = null; },
  };
  return instance;
}
