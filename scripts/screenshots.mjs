// Abre la web con un navegador real, recorre las pantallas, prueba un flujo y guarda capturas.
// Falla si hay errores de JavaScript en la consola.
// Uso: node screenshots.mjs http://127.0.0.1:8090 ../shots
import { chromium } from 'playwright';

const [base, out] = process.argv.slice(2);
const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1280, height: 900 } });
const errors = [];
page.on('pageerror', (e) => errors.push(e.message));
page.on('console', (m) => { if (m.type() === 'error') errors.push(m.text()); });

async function shot(tab, name) {
  await page.goto(base + '/#' + tab);
  await page.waitForLoadState('networkidle');
  await page.waitForTimeout(700);
  await page.screenshot({ path: `${out}/${name || tab}.png`, fullPage: true });
}

for (const tab of ['inicio', 'operaciones', 'backoffice', 'contabilidad', 'arquitectura', 'eventos']) {
  await shot(tab);
}

// Flujo: cargar una compra grande de dolares, verificarla (la frena el limite del banco) y cerrar el dia.
await page.goto(base + '/#operaciones');
await page.waitForLoadState('networkidle');
await page.selectOption('select[name=product]', { label: 'Contado USD/ARS (USD/ARS)' });
await page.fill('input[name=quantity]', '900000');
await page.click('form.trade button[type=submit]');
await page.waitForTimeout(800);
await page.click('section.detail button:has-text("Verificar")');
await page.waitForTimeout(800);
await page.screenshot({ path: `${out}/flujo-limite.png`, fullPage: true });
console.log('Mensaje tras verificar:', (await page.textContent('#flash')).trim());

await page.click('#eod-btn');
await page.waitForTimeout(1200);
await page.screenshot({ path: `${out}/flujo-cierre.png`, fullPage: true });

await page.setViewportSize({ width: 390, height: 844 });
await shot('operaciones', 'movil-operaciones');

await browser.close();
console.log('Errores de consola:', errors.length);
for (const e of errors) console.log('  ' + e);
if (errors.length) process.exit(1);
