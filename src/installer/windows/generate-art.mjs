// Draws Sparky for the setup's window, once for each display scale.
//
// Requires ImageMagick (`magick`) to turn the SVG source into PNG files.
import { execFileSync } from 'node:child_process';
import { mkdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const size = 72; // MarkSize in parts.iss
const icon = fileURLToPath(new URL('../../main/resources/app-icons/icon.svg', import.meta.url));
const marks = fileURLToPath(new URL('marks/', import.meta.url));

mkdirSync(marks, { recursive: true });

for (const percent of [100, 125, 150, 175, 200, 250, 300]) {
  const pixels = Math.floor(size * percent / 100);

  execFileSync('magick', ['-background', 'none', '-density', '1200', icon, '-resize', `${pixels}x${pixels}`,
    '-strip', `PNG32:${marks}sparky-${percent}.png`]);
}

console.log('Generated the PNG files in src/installer/windows/marks/.');
