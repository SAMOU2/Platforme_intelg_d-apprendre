#!/usr/bin/env python3
"""Exécute la recette Chromium existante et capture quatre états sur API simulées.

Prérequis : NODE_PATH pointe sur un dossier node_modules contenant
playwright-core@1.66.0 et @sparticuz/chromium@158.0.1 (Linux).
Les captures ne prouvent ni le TLS ni la persistance d'un PC1 réel.
Aucune modification du test original et aucun compte réel.
"""
import os
from pathlib import Path
import subprocess
import hashlib
import json
from PIL import Image

ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/rapport/figures/mobile'
TMP=ROOT/'.arena/rapport'


def main():
    OUT.mkdir(parents=True,exist_ok=True);TMP.mkdir(parents=True,exist_ok=True)
    test=ROOT/'outils/tests/mobile/recette-navigateur.cjs'
    script=test.read_text()
    before="path.resolve(__dirname,'../../../src/main/resources/fr/ihm2026/mobile')"
    assert before in script
    script=script.replace(before,"path.resolve(process.cwd(),'src/main/resources/fr/ihm2026/mobile')")
    additions=[("await page.getByRole('heading',{name:'Avant de commencer'}).waitFor();",'preparation-test'),
               ("await page.getByText('Le temps conseillé est écoulé.',{exact:false}).waitFor();",'evaluation')]
    for marker,name in additions:
        assert marker in script
        script=script.replace(marker,marker+f"\n        await page.screenshot({{path:path.join(process.env.IHM_MOBILE_CAPTURES,'{name}.png'),fullPage:true}});",1)
    target=TMP/'recette-illustree.cjs';target.write_text(script)
    env=dict(os.environ,IHM_MOBILE_CAPTURES=str(OUT))
    result=subprocess.run(['node','--test',str(target)],cwd=ROOT,env=env,capture_output=True,text=True)
    proofs=ROOT/'docs/rapport/preuves';proofs.mkdir(parents=True,exist_ok=True)
    (proofs/'captures-chromium.txt').write_text(result.stdout+result.stderr)
    if result.returncode:raise SystemExit(result.returncode)
    images=[]
    for name in ['connexion','tableau-de-bord','preparation-test','evaluation']:
        path=OUT/(name+'.png');im=Image.open(path)
        # Recadrage annoncé dans les légendes ; les originaux restent disponibles.
        y=400 if name=='connexion' else 0
        assert im.height>=y+844
        crop=(0,y,im.width,y+844);dest=OUT/(name+'-extrait.png')
        im.crop(crop).save(dest)
        images.append({'original':path.name,'dimensions':list(im.size),'extrait':dest.name,
                       'rectangle_extrait':list(crop),'sha256_original':hashlib.sha256(path.read_bytes()).hexdigest()})
    (OUT/'provenance.json').write_text(json.dumps({'source':'outils/tests/mobile/recette-navigateur.cjs',
        'source_sha256':hashlib.sha256(test.read_bytes()).hexdigest(),
        'reference_main':'277b7bea0cd2cf3e9145555e2e83023dfa5404ed',
        'moteur':'Chromium headless via Playwright','largeur_viewport':390,
        'api':'Routes interceptées et réponses synthétiques ; aucun PC1 réel.',
        'captures':images},ensure_ascii=False,indent=2)+'\n')
    print('Quatre captures et leurs extraits générés sur données synthétiques.')


if __name__=='__main__':main()
