// Screenshots of the preview page: node shoot.js <page.html> <out prefix> <three.min.js> view:anim:t ...
const { chromium } = require('playwright');
const fs = require('fs');
(async () => {
  const [page_, prefix, three, ...shots] = process.argv.slice(2);
  const browser = await chromium.launch({ args: ['--use-gl=swiftshader', '--enable-unsafe-swiftshader'] });
  const page = await browser.newPage({ viewport: { width: 900, height: 620 }, deviceScaleFactor: 1 });
  await page.route('https://cdn.jsdelivr.net/**', r => r.fulfill({ body: fs.readFileSync(three), contentType: 'application/javascript' }));
  page.on('pageerror', e => console.log('PAGE ERROR', e.message));
  await page.goto('file://' + page_);
  await page.waitForTimeout(800);
  for (const s of shots) {
    const [view, anim, t, hide] = s.split(':');
    await page.evaluate(([v, a, t, hide]) => {
if (!v.startsWith('cam')) window.TITAN.setView(v);
      const sel = document.getElementById('anim');
      const full = [...sel.options].map(o => o.value).find(n => n.endsWith('.' + a));
      window.TITAN.setAnim(full, parseFloat(t));
      if (hide) window.TITAN.hide(hide.split(','));
      if (v.startsWith('cam')) { const [y, p, d, x, yy, z] = v.slice(3).split('_').map(Number); window.TITAN.look(y, p, d, [x, yy, z]); }
    }, [view, anim, t, hide]);
    await page.waitForTimeout(250);
    await page.locator('#stage').screenshot({ path: `${prefix}_${view}_${anim}_${t}.png` });
  }
  await browser.close();
})();
