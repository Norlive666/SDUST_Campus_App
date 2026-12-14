import { spawnSync } from 'node:child_process';
import { mkdtempSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { build } from 'vite';
import assert from 'node:assert/strict';
import { pathToFileURL } from 'node:url';

const dir = mkdtempSync(join(tmpdir(), 'campus-test-'));
const root = 'android/app/src/main/java/com/sdust/shst/';
function run(name, args) {
  const binary = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', name) : name;
  const result = spawnSync(binary, args, { stdio: 'inherit' });
  if (result.error || result.status !== 0) throw result.error || new Error(name + ' failed');
}
try {
  run('javac', ['-encoding','UTF-8','-d',dir,root+'widget/WidgetSchedule.java',root+'notification/ClassWindow.java',
    root+'ApkTransfer.java','tests/native/CampusAndroidCheck.java']);
  run('java', ['-cp',dir,'com.sdust.shst.CampusAndroidCheck']);
  await build({ configFile:false, logLevel:'error', build:{outDir:dir, emptyOutDir:false,
    lib:{entry:'src/services/theme-palette.ts',formats:['es'],fileName:()=> 'colors.mjs'}}});
  const {themes,themeForWeek} = await import(pathToFileURL(join(dir,'colors.mjs')));
  const current = themeForWeek({}, '2026-12-14', () => 0);
  assert.ok(current.weekly && themes.some(t => t.id === current.id));
  assert.deepEqual(themeForWeek(current,current.week,()=>0.99), current);
  const luminance = hex => {
    const [r,g,b] = hex.slice(1).match(/../g).map(part => {
      const v = parseInt(part,16) / 255;
      return v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4;
    });
    return 0.2126*r + 0.7152*g + 0.0722*b;
  };
  for (const theme of themes) {
    for (const [bg, fg] of [[theme.foam,theme.accent], [theme.tint,theme.ink]]) {
      assert.ok((luminance(bg)+0.05)/(luminance(fg)+0.05) >= 4.5, theme.id + ' text contrast');
    }
    const pick = {...current,id:theme.id};
    assert.notEqual(themeForWeek(pick,'2026-12-21',()=>0).id,pick.id);
    assert.equal(themeForWeek({...pick,weekly:false},'2027-01-04').id,pick.id);
  }
  assert.ok(themes.some(t => t.id === themeForWeek({id:'unknown',weekly:false},'2026-12-14',()=>0).id));
  console.log('Theme selection and contrast: ' + (themes.length*4+3) + ' checks passed');
} finally { rmSync(dir,{recursive:true,force:true}); }
