// Hash router: "#/map" -> route "map". Pages are registered by main.js.
// A page module exports { title, mount(el, ctx) -> optional unmount() }.

const routes = new Map();
let changeHandler = () => {};

export function register(name, loader) { routes.set(name, loader); }
export function onRouteChange(fn) { changeHandler = fn; }

/** Current route name ("" for the landing page). */
export function currentRoute() {
  const h = location.hash.replace(/^#\/?/, "");
  return h.split("?")[0];
}

export function go(name) {
  const target = "#/" + name;
  if (location.hash === target) changeHandler(currentRoute());
  else location.hash = target;
}

export function hasRoute(name) { return routes.has(name); }
export function loaderFor(name) { return routes.get(name); }

export function startRouter() {
  window.addEventListener("hashchange", () => changeHandler(currentRoute()));
  changeHandler(currentRoute());
}
