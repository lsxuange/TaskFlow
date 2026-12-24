<script setup>
import { onLaunch } from '@dcloudio/uni-app'
import { useUserStore } from './store/user'
import { TOKEN_KEY } from './utils/request'

onLaunch(() => {
  uni.$on('taskflow:auth-cleared', () => {
    useUserStore().clearLogin()
  })

  if (uni.getStorageSync(TOKEN_KEY)) {
    uni.reLaunch({
      url: '/pages/workbench/index'
    })
  }
})
</script>

<style lang="scss">
page {
  --tf-mist-blue: #{$tf-mist-blue};
  --tf-cobalt-blue: #{$tf-cobalt-blue};
  --tf-cobalt-deep: #{$tf-cobalt-deep};
  --tf-amber: #{$tf-amber};
  --tf-ink: #{$tf-ink};
  --tf-muted: #{$tf-muted};
  --tf-page-bg: #{$tf-page-bg};
  --tf-surface: #{$tf-surface};
  --tf-line: #d7e7f3;
  --tf-soft: #e9f4fe;
  --tf-warm: #fff3d9;
  --tf-warning: #874b00;
  --tf-radius: 16px;
  --tf-gap: 16px;
  --tf-shadow: 0 6px 22px rgba(15, 75, 120, .055), 0 1px 3px rgba(15, 75, 120, .035);
  --tf-motion-fast: #{$tf-motion-fast};
  --tf-motion-base: #{$tf-motion-base};
  --tf-ease: cubic-bezier(.2, .75, .25, 1);
  background: $tf-page-bg;
  background-image: radial-gradient(ellipse at 12% 0, rgba($tf-mist-blue, .86), transparent 72%), linear-gradient(140deg, #eaf6ff, #f7fbff);
  background-size: 100% 520px, 100% 100%;
  background-repeat: no-repeat;
  color: var(--tf-ink);
  font: 28rpx/1.55 -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif;
}

view, text, input, textarea, button, image { box-sizing: border-box; }
.uni-popup { z-index: 1000 !important; }

/* 沿用日期选择器的今天标记，给居中的双位日期留出空间。 */
.uni-date .uni-calendar-item__weeks-box .uni-calendar-item--today {
  top: 1px;
  left: calc(50% + 7px);
  right: auto;
  width: 13px;
  height: 13px;
  background: transparent;
  color: #527898;
  font-size: 11px;
  font-weight: 400;
  line-height: 13px;
  text-align: center;
  pointer-events: none;
}
.uni-date .uni-calendar-item--today::before { content: '今'; }
.uni-date .uni-calendar-item__weeks-box .uni-calendar-item--checked + .uni-calendar-item--today {
  background: #fff;
}

.tf-page { min-height: calc(100vh - var(--window-bottom, 0px)); }
.tf-card {
  min-width: 0;
  background: var(--tf-surface);
  border: 1px solid var(--tf-line);
  border-radius: var(--tf-radius);
  box-shadow: var(--tf-shadow);
}
.tf-brand-mark {
  position: relative;
  width: 32px;
  height: 32px;
  border-radius: 10px;
  background: linear-gradient(145deg, #37b9ff, $tf-cobalt-blue 45%, #005ba9);
  box-shadow: inset 0 1px 2px rgba(255,255,255,.6), 0 3px 7px rgba(0,100,190,.17);
}
.tf-brand-mark::before {
  position: absolute;
  content: '';
  width: 14px;
  height: 7px;
  left: 8px;
  top: 9px;
  border-left: 3px solid white;
  border-bottom: 3px solid white;
  transform: rotate(-45deg);
}
.tf-lift { cursor: pointer; }
.tf-title { display: block; font-size: 42rpx; font-weight: 750; line-height: 1.35; letter-spacing: -.025em; }
.tf-caption { display: block; margin-top: 5px; color: var(--tf-muted); font-size: 13px; }
.tf-heading { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 20px; }
.tf-heading > view { min-width: 0; }
.tf-heading > button { flex-shrink: 0; }

button { border-radius: 11px; color: var(--tf-ink); }
button.tf-action::after { display: none; }
button[disabled] { cursor: not-allowed; }
button.tf-action {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin: 0;
  padding: 0;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: inherit;
  font: inherit;
  line-height: 1.45;
  text-align: inherit;
  overflow: visible;
}
button.tf-action[disabled] { opacity: .55; }
.tf-btn, button.tf-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 44px;
  padding: 0 18px;
  border-radius: 12px;
  font-size: 14px;
  font-weight: 600;
  white-space: nowrap;
}
.tf-btn-primary, button.tf-btn-primary {
  color: #fff;
  background: linear-gradient(165deg, var(--tf-cobalt-blue) -60%, #0075c9 48%, #0063b0);
  box-shadow: inset 0 1px 1px rgba(255,255,255,.36), 0 5px 13px rgba(3, 115, 201, .2);
}
.tf-btn-plain, button.tf-btn-plain { color: var(--tf-cobalt-deep); background: #fff; border: 1px solid var(--tf-line); }
button.tf-link { min-height: 36px; color: var(--tf-cobalt-deep); font-size: 13px; font-weight: 600; gap: 3px; }
.tf-btn.is-disabled { opacity: .62; pointer-events: none; }
.tf-segments { display: inline-flex; gap: 3px; padding: 4px; background: #deedf9; border-radius: 12px; }
.tf-segments .tf-action { flex: 1 0 auto; padding: 7px 14px; color: #44647e; font-size: 13px; white-space: nowrap; }
.tf-segments .tf-action.is-active { background: white; color: #005f9e; font-weight: 650; box-shadow: 0 2px 5px rgba(16, 59, 96, .09); }
.tf-search { display: flex; align-items: center; gap: 10px; padding: 5px 5px 5px 15px; border-radius: 13px; }
.tf-search input { min-width: 0; flex: 1; font-size: 14px; }
.tf-search .tf-action { margin: 0; padding: 9px 16px; background: var(--tf-soft); color: var(--tf-cobalt-deep); font-size: 13px; font-weight: 600; }

/* #ifdef H5 */
body { background: $tf-page-bg; }
[role='button']:not([aria-disabled='true']), button:not([disabled]), picker:not([disabled]) { cursor: pointer; }
button:focus-visible, [tabindex]:focus-visible { outline: 3px solid #057ac8; outline-offset: 3px; }
.tf-search:focus-within, .tf-page .text-input:focus-within, .tf-page textarea:focus-within {
  border-color: var(--tf-cobalt-blue);
  box-shadow: 0 0 0 3px rgba(3, 141, 236, .13);
}
@media screen and (min-width: 768px) {
  /* UniApp reserves space on the page wrapper as well as rendering the tab bar. */
  .uni-tabbar, .uni-tabbar-bottom, .uni-tabbar-top, .uni-app--showtabbar uni-page-wrapper::after { display: none !important; }
  .uni-app--showtabbar uni-page-wrapper { height: 100%; }
  uni-page { --tab-bar-height: 0px !important; --window-bottom: 0px !important; }
  page { --tf-gap: 20px; --tf-radius: 18px; --tf-header-height: 72px; font-size: 15px; }
  .tf-page {
    width: 100%;
    max-width: calc(var(--tf-content-width, 1280px) + 56px);
    min-height: calc(100vh - var(--tf-header-height));
    padding: 32px 28px 56px;
    margin: 0 auto;
  }
  .tf-title { font-size: 28px; }
  .tf-caption { font-size: 14px; }
  .tf-heading { margin-bottom: 24px; }
  .tf-page .tf-card, .tf-page .tf-card text { user-select: text; }
  .tf-page button, .tf-page button text { user-select: none; }
}
@media (hover: hover) and (pointer: fine) {
  .tf-lift:hover, .tf-lift:focus-within { border-color: #96cdef; }
  button.tf-link:hover { text-decoration: underline; }
  .tf-segments .tf-action:hover:not(.is-active), .tf-btn-plain:hover { background: #f3faff; color: #005f9e; }
}
@media (hover: hover) and (pointer: fine) and (prefers-reduced-motion: no-preference) {
  .tf-lift { transition: transform var(--tf-motion-fast) var(--tf-ease); }
  .tf-lift:hover { transform: translate3d(0, -2px, 0); }
}
/* #endif */
@media (prefers-reduced-motion: no-preference) {
  button:not([disabled]) { transition: opacity 120ms ease; }
  button:not([disabled]):active { opacity: .78; }
}
@media (prefers-reduced-motion: reduce) {
  *, *::before, *::after {
    animation-duration: .01ms !important;
    animation-delay: 0ms !important;
    animation-iteration-count: 1 !important;
    transition-duration: 0ms !important;
    scroll-behavior: auto !important;
  }
}

.field-label { display: block; margin-bottom: 7px; color: var(--tf-ink); font-size: 14px; font-weight: 600; }
.field-box { display: flex; align-items: center; height: 48px; padding: 0 14px; background: #f7fbff; border: 1px solid #cddfec; border-radius: 12px; }
.field-box.is-focused { background: white; border-color: var(--tf-cobalt-blue); box-shadow: 0 0 0 3px rgba(3, 141, 236, .11); }
.field-box.is-error { border-color: #cf323c; background: #fff7f7; }
.field-box.is-disabled { opacity: .6; }
.field-input { min-width: 0; flex: 1; height: 100%; margin-left: 10px; color: var(--tf-ink); font-size: 15px; background: transparent; }
.field-placeholder { color: #6c8092; font-size: 14px; }
.field-action, button.field-action { display: flex; align-items: center; justify-content: center; width: 40px; height: 40px; margin-right: -8px; }
.field-error { display: block; margin-top: 6px; padding-left: 2px; color: #b32e3a; font-size: 13px; line-height: 1.4; }
</style>
