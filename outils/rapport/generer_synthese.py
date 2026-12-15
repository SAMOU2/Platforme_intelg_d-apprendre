#!/usr/bin/env python3
"""Version courte du rapport, avec les huit diagrammes originaux de diagrammes-v2.

Réutilise les fonctions de mise en page sans régénérer/écraser le rapport de 28 pages.
Dépendances : requirements.txt. Lancer depuis la racine avec Python 3.11+.
Les deux modèles d'entités sont identifiés comme vues de données/classes métier,
pas présentés comme des diagrammes des classes Java extraits du code.
"""
from __future__ import annotations

import copy
import hashlib
import json
import re
from pathlib import Path
from zipfile import ZipFile

from docx import Document
import pypdfium2 as pdfium
from PIL import Image, ImageDraw, ImageFont

import generer_rapport as mise_en_page

ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/rapport-synthetique'
INPUT=Path(__file__).with_name('contenu-synthetique.json')
NAME='Rapport-synthetique-avec-diagrammes'


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def markdown(pages):
    parts=['# Rapport synthétique avec diagrammes\n\nRéférence : main `277b7be` · version 0.15.1.\n']
    for i,p in enumerate(pages,1):
        parts.append(f"\n## Page logique {i} — {p['title']}\n")
        parts.extend(t+'\n' for t in p.get('paragraphs',[]))
        for sub in p.get('subsections',[]):parts.extend(['### '+sub['title']+'\n',sub['text']+'\n'])
        if 'figure' in p:
            url='../'+p['figure'].removeprefix('docs/')
            parts.append(f"![{p['caption']}]({url})\n")
        if 'screens' in p:
            for f in p['screens']:parts.append(f'![Capture Chromium sur données synthétiques](../{f.removeprefix("docs/")})\n')
            parts.append(p['caption']+'\n')
        if 'table' in p:
            t=p['table'];parts.append('| '+' | '.join(t['headers'])+' |\n| '+' | '.join(['---']*len(t['headers']))+' |\n'+''.join('| '+' | '.join(r)+' |\n' for r in t['rows']))
        parts.extend(t+'\n' for t in p.get('paragraphs_after',[]))
        if 'callout' in p:parts.append('> '+p['callout']+'\n')
        if p.get('sources'):parts.append('Sources : '+', '.join(p['sources'])+'\n')
    parts.append('\n## Références détaillées\n')
    for k,(title,source) in mise_en_page.SOURCES.items():parts.append(f'[{k}] {title} — {source}\n')
    parts.append('[D01] docs/sources-v2/diagrammes-du-projet-v2.md ; docs/preuves/diagrammes-v2/.\n')
    (OUT/'Rapport-synthetique-source.md').write_text('\n'.join(parts),encoding='utf-8')


def main():
    OUT.mkdir(parents=True,exist_ok=True)
    pages=json.loads(INPUT.read_text(encoding='utf-8'))
    assert len(pages)==15
    diagrams=[ROOT/p['figure'] for p in pages if 'diagrammes-v2/' in p.get('figure','')]
    assert len(diagrams)==8
    originals={str(p.relative_to(ROOT)):sha(p) for p in diagrams}
    # Les chemins absolus restent uniquement en mémoire pendant le rendu.
    render=copy.deepcopy(pages)
    for p in render:
        if 'screens' in p:p['screens']=[str(ROOT/f) for f in p['screens']]
    docx=mise_en_page.make_docx(render,out=OUT,figures=ROOT,filename=NAME+'.docx')
    doc=Document(docx)
    doc.core_properties.title='Rapport synthétique — Plateforme intelligente d’apprentissage'
    doc.core_properties.subject='Synthèse en 15 pages logiques, avec diagrammes du projet'
    doc.save(docx)
    pdf_path=mise_en_page.make_pdf(render,out=OUT,figures=ROOT,filename=NAME+'.pdf')
    markdown(pages)
    # Contrôles des fichiers et des images effectivement incorporées dans le DOCX.
    with ZipFile(docx) as z:
        assert z.testzip() is None
        xml=z.read('word/document.xml').decode()
        assert xml.count('w:type="page"')==14
        embedded={hashlib.sha256(z.read(n)).hexdigest() for n in z.namelist() if n.startswith('word/media/')}
    for image in diagrams:assert sha(image) in embedded, f'Diagramme non incorporé : {image}'
    assert len(doc.inline_shapes)==11
    pdf=pdfium.PdfDocument(pdf_path)
    assert len(pdf)==15, f'PDF {len(pdf)} pages au lieu de 15 : revoir la mise en page.'
    text=[]
    for i,page in enumerate(pdf):
        t=page.get_textpage().get_text_range().replace('\r','')
        assert pages[i]['title'].split('—')[0][:20] in t,(i+1,pages[i]['title'])
        text.append(t)
    previews=OUT/'apercu';previews.mkdir(exist_ok=True)
    for i in [0,3,4,6,9,12,13]:pdf[i].render(scale=1.5).to_pil().save(previews/f'page-{i+1:02d}.png')
    # Planche d'aperçu provenant du PDF de référence, pas d'un rendu Word.
    sheet=Image.new('RGB',(1000,5*370+44),'#E8EDF1');draw=ImageDraw.Draw(sheet)
    fnt=ImageFont.truetype(str(mise_en_page.REG),16)
    draw.text((12,10),'Rapport synthétique • aperçu des 15 pages du PDF de référence',font=fnt,fill='#142C44')
    for i,page in enumerate(pdf):
        im=page.render(scale=.5).to_pil();im.thumbnail((310,335),Image.Resampling.LANCZOS)
        x=13+(i%3)*332;y=44+(i//3)*370
        sheet.paste(im,(x,y));draw.text((x,y+339),f'Page {i+1:02d}',font=fnt,fill='#142C44')
    sheet.save(OUT/'Apercu-rapport-synthetique.png',optimize=True)
    pdf.close()
    for p in diagrams:assert sha(p)==originals[str(p.relative_to(ROOT))]
    result={'reference_main':mise_en_page.REF,'version':'0.15.1',
            'pages_logiques_docx':15,'pages_pdf_verifiees':15,'rapport_initial_pages':28,
            'sauts_page_docx':14,'illustrations_docx':11,'diagrammes_v2_incorpores_sans_modification':originals,
            'autres_illustrations':{'architecture':1,'captures_chromium_deja_existantes_sur_fixtures':2},
            'modeles_structurels':'Les PNG 02 et 03 sont des modèles de données/classes métier, pas une extraction des classes Java.',
            'mots_pdf_hors_textes_des_images':len(re.findall(r'\S+','\n'.join(text))),
            'rendu_word_ou_libreoffice':False,'nouvelle_execution_tests_application':False,
            'rapport_complet_conserve':True}
    (OUT/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
    print(json.dumps(result,ensure_ascii=False,indent=2))
    print('Livrable :',docx.relative_to(ROOT))


if __name__=='__main__':main()
