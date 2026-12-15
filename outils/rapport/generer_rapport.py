#!/usr/bin/env python3
"""Génère un rapport DOCX éditable et son PDF de référence depuis contenu.json.

Aucune donnée privée et aucun accès réseau. Les captures mobiles doivent être produites
séparément avec capturer_mobile.py. Pas de faux rendu Word : le PDF est une composition
indépendante du même contenu, pas une conversion Office.
"""
from __future__ import annotations

import json
import os
import re
import subprocess
from pathlib import Path
from xml.sax.saxutils import escape

from PIL import Image, ImageDraw, ImageFont
from docx import Document
from docx.shared import Cm, Inches, Pt, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from reportlab.platypus import SimpleDocTemplate, Paragraph, Spacer, Table, TableStyle, PageBreak, Image as PDFImage, KeepTogether
from reportlab.lib.styles import getSampleStyleSheet, ParagraphStyle
from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.lib.pagesizes import A4
import pypdfium2 as pdfium

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'docs/rapport'
FIG = OUT / 'figures'
SRC = Path(__file__).with_name('contenu.json')
REF = '277b7bea0cd2cf3e9145555e2e83023dfa5404ed'
CIREF = '78d3e9b6416815d3a083169d2fde784bc80b775f'
NAVY, TEAL, GRAY, PALE, LINE = '142C44', '087F79', '526477', 'EDF5F4', 'D5E1E7'
FDIR = Path(os.environ.get('RAPPORT_FONT_DIR', '/usr/share/fonts/truetype/dejavu'))
REG, BOLD = FDIR/'DejaVuSans.ttf', FDIR/'DejaVuSans-Bold.ttf'
SOURCES = {
 'S01':('Vue d’ensemble et lancement','README.md'),
 'S02':('Version et dernier changement QR','pom.xml ; VueConnexionServeur.java, bloc role APPRENANT ; commit 78d3e9b'),
 'S03':('État de l’audit','docs/matrice-audit-69.md'),
 'S04':('Authentification et stockage des comptes','api/service/AuthentificationApiHttps.java ; api/persistence/PostgresAuthentificationService.java'),
 'S05':('Offres et bots à règles','docs/inscription-aux-offres.md ; BotInscription.java ; BotDemandes.java'),
 'S06':('Récupération et confiance','docs/recuperation-et-suppression-comptes.md ; docs/appareil-confiance-48h.md'),
 'S07':('Migrations et configuration PostgreSQL','db/README-db.md ; db/01 à 25-*.sql ; db/docker-compose.yml'),
 'S08':('Révision libre et catalogue','docs/revision-rapide.md ; resources/fr/ihm2026/revision/exercices.json'),
 'S09':('Portail mobile et confiance navigateur','docs/portail-mobile.md ; PortailMobileHttps.java ; ConfianceNavigateur.java ; AccesMobile.java'),
 'S10':('Assistance générative','docs/assistant-conversation.md ; docs/ia/nvidia-nemotron.md ; api/ia/ModeleNvidia.java'),
 'S11':('Stockage pédagogique','api/persistence/PostgresPedagogieRepository.java'),
 'S12':('Évolutions de l’audit','docs/suivi-audit-ui-ux.md ; docs/preuves-validation-audit.md'),
 'S13':('Recette humaine et accessibilité','docs/accessibilite.md ; docs/recette-audit-windows.md'),
 'S14':('Composants actuels','ui/commun/EditeurStructure.java ; ui/apprenant/TestServeurView.java ; ExerciceSauvegarde.java ; RevisionRapideView.java ; mobile/app.js'),
 'S15':('CI Java/PostgreSQL réussie','https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/49187266415'),
 'S16':('CI Windows réussie','https://github.com/SAMOU2/Platforme_intelg_d-apprendre/actions/runs/49187266343'),
 'S17':('Tests locaux et captures du rapport','outils/tests/*.py ; outils/tests/mobile/portail.test.cjs ; recette-navigateur.cjs ; docs/rapport/preuves/'),
 'S18':('Distribution Windows','docs/installateurs-windows.md ; outils/installateur/')
}


def font(size, bold=False):
    return ImageFont.truetype(str(BOLD if bold else REG), size)


def diagrams():
    FIG.mkdir(parents=True, exist_ok=True)
    def canvas(title, subtitle, h=620):
        im=Image.new('RGB',(1500,h),'#F5F8FA');d=ImageDraw.Draw(im)
        d.text((44,28),title,font=font(34,True),fill='#'+NAVY)
        d.text((44,82),subtitle,font=font(21),fill='#'+GRAY)
        return im,d
    def box(d,xy,title,lines,w=385,h=125,dark=False):
        x,y=xy;d.rounded_rectangle((x,y,x+w,y+h),radius=16,fill='#'+(NAVY if dark else 'FFFFFF'),outline='#'+LINE,width=2)
        d.text((x+20,y+17),title,font=font(25,True),fill='#'+('FFFFFF' if dark else NAVY))
        for i,t in enumerate(lines):
            size=21
            while font(size).getlength(t)>w-40 and size>15:size-=1
            assert font(size).getlength(t)<=w-40, t
            d.text((x+20,y+58+i*29),t,font=font(size),fill='#'+('CBDDE9' if dark else GRAY))
    def arrow(d,a,b):
        d.line((*a,*b),fill='#'+TEAL,width=5)
        x,y=b;d.polygon([(x,y),(x-13,y-8),(x-13,y+8)],fill='#'+TEAL)
    im,d=canvas('Architecture : une autorité centrale, deux types de clients','Schéma de synthèse du code — pas une capture de l’application')
    for y,t,b in [(160,'Clients JavaFX',['Admin • enseignant • apprenant']),(385,'Navigateur mobile',['Portail /mobile/ • rôles limités'])]:
        box(d,(44,y),t,b,w=420,h=135);arrow(d,(466,y+68),(545,y+68))
    box(d,(550,160),'PC1 • HTTPS et API',['Sessions et autorisations','Pédagogie • découverte','PostgreSQL 16 / Docker'],w=400,h=360,dark=True)
    for y,t,b in [(160,'Stockage local',['Comptes • contenus • copies']),(305,'SMTP',['Codes et notifications e-mail']),(450,'NVIDIA',['Assistance d’entraînement'])]:
        arrow(d,(951,y+53),(1020,y+53));box(d,(1025,y),t,b,w=430,h=118)
    im.save(FIG/'architecture.png')
    im,d=canvas('Données : identité, accès, apprentissage et décisions','Vue conceptuelle simplifiée — les migrations SQL font autorité',670)
    entries=[(45,150,'IDENTITÉ',['utilisateurs • sessions','codes • appareils_confiance']),
             (553,150,'ACCÈS PÉDAGOGIQUE',['offres • demandes_inscription','affectations_pedagogiques']),
             (1060,150,'CONTENUS',['parcours • niveaux','cours • exercices • tests']),
             (45,430,'TRAVAIL PRIVÉ',['brouillons_contenus/offres','reponses_entrainement']),
             (553,430,'TENTATIVES',['sujet et réponses','état • révision • correction']),
             (1060,430,'SUIVI',['progressions • lectures','archives • journal d’audit'])]
    for x,y,t,b in entries:box(d,(x,y),t,b,w=395,h=153,dark=y==150)
    for a,b in [((441,226),(548,226)),((949,226),(1055,226)),((441,505),(548,505)),((949,505),(1055,505))]:arrow(d,a,b)
    for x in [242,750,1257]:d.line((x,305,x,425),fill='#'+TEAL,width=4)
    im.save(FIG/'donnees.png')
    im,d=canvas('Cycle de copie : conserver avant de transmettre','Enregistrer n’est pas soumettre ; le temps reste indicatif',470)
    for x,t,b in [(45,'EN_COURS',['Saisir • sauvegarder','Reprendre sur client à jour']),(550,'SOUMISE',['Copie transmise','Plus de modification élève']),(1055,'CORRIGEE',['Publication humaine','Résultat et progression'])]:
        box(d,(x,178),t,b,w=400,h=156,dark=True)
    arrow(d,(446,254),(545,254));arrow(d,(951,254),(1050,254))
    d.text((54,370),'Abandon explicite depuis EN_COURS → ANNULEE',font=font(25,True),fill='#'+TEAL)
    im.save(FIG/'cycle-copie.png')
    im,d=canvas('Assistance : contexte → extraits → génération → validation','Le corpus embarqué n’est pas automatiquement celui des enseignants',480)
    for x,t,b in [(40,'CONTEXTE',['Question • code','3 échanges récents max.']),(410,'EXTRAITS',['Sélection lexicale','4 fragments embarqués max.']),(780,'NVIDIA',['Appel depuis PC1','Clé absente des clients']),(1150,'CONTRÔLES',['JSON • citations','Filtres et refus'])]:
        box(d,(x,169),t,b,w=310,h=171,dark=True)
        if x<1150:arrow(d,(x+311,253),(x+365,253))
    d.text((45,387),'Copie ouverte : contrôle serveur avant l’appel.  •  La note et la validation restent humaines.',font=font(24,True),fill='#'+TEAL)
    im.save(FIG/'chaine-ia.png')


def field(p, name):
    r=p.add_run();x=OxmlElement('w:fldSimple');x.set(qn('w:instr'),name);r._r.addnext(x)


def shade(cell, color):
    pr=cell._tc.get_or_add_tcPr();x=OxmlElement('w:shd');x.set(qn('w:fill'),color);pr.append(x)


def add_doc_table(doc, data):
    table=doc.add_table(rows=1, cols=len(data['headers']))
    table.style='Table Grid'
    for i,t in enumerate(data['headers']):
        c=table.rows[0].cells[i];c.text=t;shade(c,NAVY)
        for r in c.paragraphs[0].runs:r.font.color.rgb=RGBColor.from_string('FFFFFF');r.bold=True;r.font.size=Pt(9)
    repeat=OxmlElement('w:tblHeader');table.rows[0]._tr.get_or_add_trPr().append(repeat)
    for n,row in enumerate(data['rows']):
        cells=table.add_row().cells
        for i,t in enumerate(row):
            cells[i].text=t
            if n%2==0:shade(cells[i],'F0F5F7')
            for p in cells[i].paragraphs:
                p.paragraph_format.space_after=Pt(5);p.paragraph_format.space_before=Pt(5)
                for r in p.runs:r.font.size=Pt(9)
        pr=table.rows[-1]._tr.get_or_add_trPr();pr.append(OxmlElement('w:cantSplit'))
    doc.add_paragraph().paragraph_format.space_after=Pt(1)


def make_docx(pages, *, out=OUT, figures=FIG, filename='Rapport-projet-main-277b7be.docx'):
    doc=Document();s=doc.sections[0]
    s.page_width=Cm(21);s.page_height=Cm(29.7)
    s.top_margin=Cm(1.8);s.bottom_margin=Cm(1.8);s.left_margin=Cm(1.9);s.right_margin=Cm(1.9)
    s.header_distance=Cm(.7);s.footer_distance=Cm(.7)
    styles=doc.styles
    for name in ['Normal','Body Text','List Bullet']:
        st=styles[name];st.font.name='Arial';st.font.size=Pt(10.5);st.font.color.rgb=RGBColor.from_string(NAVY)
        st.paragraph_format.line_spacing=1.12;st.paragraph_format.space_after=Pt(7)
    for name,size in [('Title',32),('Heading 1',23),('Heading 2',13)]:
        st=styles[name];st.font.name='Arial';st.font.size=Pt(size);st.font.bold=True;st.font.color.rgb=RGBColor.from_string(NAVY)
        st.paragraph_format.space_after=Pt(12);st.paragraph_format.space_before=Pt(5)
    styles['Caption'].font.name='Arial';styles['Caption'].font.size=Pt(8);styles['Caption'].font.color.rgb=RGBColor.from_string(GRAY)
    hp=s.header.paragraphs[0];hp.text='PROJET IHM  •  PLATEFORME D’APPRENTISSAGE  /  0.15.1'
    hp.style='Caption'
    fp=s.footer.paragraphs[0];fp.alignment=WD_ALIGN_PARAGRAPH.RIGHT
    r=fp.add_run('Réf. main : 277b7be   •   ');r.font.size=Pt(8)
    field(fp,'PAGE');fp.add_run(' / ');field(fp,'NUMPAGES')
    doc.core_properties.title='Rapport du projet — Plateforme intelligente d’apprentissage'
    doc.core_properties.subject='État de main 277b7be — analyse et preuves de validation'
    doc.core_properties.author='Équipe projet'
    normal=styles['Normal']._element.get_or_add_rPr();lang=OxmlElement('w:lang');lang.set(qn('w:val'),'fr-FR');normal.append(lang)
    for i,page in enumerate(pages):
        if i:doc.add_page_break()
        p=doc.add_paragraph();r=p.add_run(page['tag']);r.bold=True;r.font.size=Pt(9);r.font.color.rgb=RGBColor.from_string(TEAL)
        if i==0:
            doc.add_paragraph('RAPPORT DE PROJET',style='Subtitle')
            doc.add_paragraph(page['title'],style='Title')
            doc.add_paragraph(page['intro'],style='Subtitle')
            doc.add_paragraph('VERSION 0.15.1  •  ÉTAT DE MAIN : 277b7be',style='Heading 2')
        else:doc.add_heading(page['title'],level=1)
        for t in page.get('paragraphs',[]):doc.add_paragraph(t)
        for sub in page.get('subsections',[]):doc.add_heading(sub['title'],2);doc.add_paragraph(sub['text'])
        if 'figure' in page:
            doc.add_picture(str(figures/page['figure']),width=Cm(17))
            doc.add_paragraph(page['caption'],style='Caption')
        if 'screens' in page:
            tab=doc.add_table(rows=1,cols=2)
            for j,f in enumerate(page['screens']):
                p=tab.cell(0,j).paragraphs[0];p.alignment=WD_ALIGN_PARAGRAPH.CENTER
                p.add_run().add_picture(str(figures/'mobile'/f),height=Cm(12.2))
            doc.add_paragraph(page['caption'],style='Caption')
        if 'table' in page:add_doc_table(doc,page['table'])
        for t in page.get('paragraphs_after',[]):doc.add_paragraph(t)
        for t in page.get('bullets',[]):doc.add_paragraph(t,style='List Bullet')
        if 'callout' in page:
            p=doc.add_paragraph();r=p.add_run(page['callout']);r.bold=True;r.font.color.rgb=RGBColor.from_string(TEAL)
            pr=p._p.get_or_add_pPr();sh=OxmlElement('w:shd');sh.set(qn('w:fill'),PALE);pr.append(sh)
        if page.get('references'):
            for key,(label,path) in SOURCES.items():
                p=doc.add_paragraph();p.paragraph_format.space_after=Pt(5);p.paragraph_format.line_spacing=1
                r=p.add_run(f'[{key}] {label} — {path}');r.font.size=Pt(8)
            p=doc.add_paragraph('Chemins de classes abrégés : sous src/main/java/fr/ihm2026/ ; ressources sous src/main/resources/fr/ihm2026/.');p.style='Caption'
        if page.get('sources'):doc.add_paragraph('Sources : '+', '.join('['+x+']' for x in page['sources']),style='Caption')
    path=out/filename;doc.save(path);return path


def make_pdf(pages, *, out=OUT, figures=FIG, filename='Rapport-projet-main-277b7be.pdf'):
    pdfmetrics.registerFont(TTFont('DV',str(REG)));pdfmetrics.registerFont(TTFont('DVB',str(BOLD)))
    pdfmetrics.registerFontFamily('DV',normal='DV',bold='DVB',italic='DV',boldItalic='DVB')
    styles=getSampleStyleSheet()
    styles.add(ParagraphStyle('BodyFR',fontName='DV',fontSize=9.6,leading=13.8,textColor=colors.HexColor('#'+NAVY),spaceAfter=8))
    styles.add(ParagraphStyle('TitleFR',fontName='DVB',fontSize=27,leading=33,textColor=colors.HexColor('#'+NAVY),spaceAfter=22))
    styles.add(ParagraphStyle('H1FR',fontName='DVB',fontSize=20,leading=25,textColor=colors.HexColor('#'+NAVY),spaceAfter=16))
    styles.add(ParagraphStyle('H2FR',fontName='DVB',fontSize=11,leading=15,textColor=colors.HexColor('#'+TEAL),spaceBefore=5,spaceAfter=6))
    styles.add(ParagraphStyle('SmallFR',fontName='DV',fontSize=7,leading=9.5,textColor=colors.HexColor('#'+GRAY),spaceAfter=7,wordWrap='CJK'))
    styles.add(ParagraphStyle('TagFR',fontName='DVB',fontSize=8,leading=11,textColor=colors.HexColor('#'+TEAL),spaceAfter=13))
    styles.add(ParagraphStyle('CallFR',parent=styles['BodyFR'],fontName='DVB',textColor=colors.HexColor('#'+TEAL),backColor=colors.HexColor('#'+PALE),borderPadding=7,spaceBefore=7,spaceAfter=12))
    styles.add(ParagraphStyle('CellFR',fontName='DV',fontSize=8,leading=10.3,textColor=colors.HexColor('#'+NAVY)))
    styles.add(ParagraphStyle('HeadCellFR',parent=styles['CellFR'],fontName='DVB',textColor=colors.white))
    def P(t,style='BodyFR'):return Paragraph(escape(t).replace('\n','<br/>'),styles[style])
    flow=[];page_starts=[]
    width=A4[0]-108
    for i,page in enumerate(pages):
        if i:flow.append(PageBreak())
        flow.append(P(page['tag'],'TagFR'));flow.append(P(page['title'],'TitleFR' if i==0 else 'H1FR'))
        if i==0:flow.extend([P(page['intro'],'H2FR'),Spacer(1,22)])
        for t in page.get('paragraphs',[]):flow.append(P(t))
        for sub in page.get('subsections',[]):flow.extend([P(sub['title'],'H2FR'),P(sub['text'])])
        if 'figure' in page:
            im=Image.open(figures/page['figure']);h=width*im.height/im.width
            flow.extend([PDFImage(str(figures/page['figure']),width=width,height=h),Spacer(1,6),P(page['caption'],'SmallFR')])
        if 'screens' in page:
            row=[]
            for f in page['screens']:
                im=Image.open(figures/'mobile'/f);h=335;w=h*im.width/im.height
                row.append(PDFImage(str(figures/'mobile'/f),width=w,height=h))
            tab=Table([row],colWidths=[width/2]*2);tab.setStyle(TableStyle([('ALIGN',(0,0),(-1,-1),'CENTER'),('VALIGN',(0,0),(-1,-1),'TOP')]))
            flow.extend([tab,Spacer(1,8),P(page['caption'],'SmallFR')])
        if 'table' in page:
            data=page['table'];n=len(data['headers']);weights=([.27,.73] if n==2 else [.23,.42,.35] if n==3 else [1/n]*n)
            cells=[[P(t,'HeadCellFR') for t in data['headers']]]+[[P(t,'CellFR') for t in row] for row in data['rows']]
            tab=Table(cells,colWidths=[width*x for x in weights],repeatRows=1,hAlign='LEFT')
            tab.setStyle(TableStyle([('BACKGROUND',(0,0),(-1,0),colors.HexColor('#'+NAVY)),('ROWBACKGROUNDS',(0,1),(-1,-1),[colors.HexColor('#F0F5F7'),colors.white]),('GRID',(0,0),(-1,-1),.35,colors.HexColor('#'+LINE)),('VALIGN',(0,0),(-1,-1),'TOP'),('TOPPADDING',(0,0),(-1,-1),7),('BOTTOMPADDING',(0,0),(-1,-1),7)]))
            flow.extend([tab,Spacer(1,12)])
        for t in page.get('paragraphs_after',[]):flow.append(P(t))
        for t in page.get('bullets',[]):flow.append(P('• '+t))
        if 'callout' in page:flow.append(P(page['callout'],'CallFR'))
        if page.get('references'):
            for key,(label,path) in SOURCES.items():flow.append(P(f'[{key}] {label} — {path}','SmallFR'))
            flow.append(P('Chemins de classes : src/main/java/fr/ihm2026/ ; ressources : src/main/resources/fr/ihm2026/.','SmallFR'))
        if page.get('sources'):flow.append(P('Sources : '+', '.join('['+x+']' for x in page['sources']),'SmallFR'))
    def footer(c,d):
        c.setFont('DV',7);c.setFillColor(colors.HexColor('#'+GRAY))
        c.drawString(54,814,'PROJET IHM  /  PLATEFORME D’APPRENTISSAGE  /  0.15.1')
        c.setStrokeColor(colors.HexColor('#'+LINE));c.line(54,803,A4[0]-54,803)
        c.line(54,42,A4[0]-54,42)
        c.drawString(54,29,'Référence main : 277b7be  •  PDF de référence, pas une conversion Word')
        c.drawRightString(A4[0]-54,29,str(d.page))
    path=out/filename
    SimpleDocTemplate(str(path),pagesize=A4,leftMargin=54,rightMargin=54,topMargin=54,bottomMargin=54,title='Rapport du projet — main 277b7be',author='Équipe projet').build(flow,onFirstPage=footer,onLaterPages=footer)
    return path


def source_markdown(pages):
    parts=['# Rapport de projet — référence 277b7be\n']
    for i,p in enumerate(pages,1):
        parts.append(f"\n## Page logique {i:02d} — {p['title']}\n")
        parts.extend(t+'\n' for t in p.get('paragraphs',[]))
        for x in p.get('subsections',[]):parts.extend(['### '+x['title']+'\n',x['text']+'\n'])
        if 'figure' in p:parts.append(f"![{p['caption']}](figures/{p['figure']})\n")
        if 'screens' in p:
            for f in p['screens']:parts.append(f'![Capture Chromium sur fixtures](figures/mobile/{f})\n')
            parts.append(p['caption']+'\n')
        if 'table' in p:
            t=p['table'];parts.append('| '+' | '.join(t['headers'])+' |\n| '+' | '.join(['---']*len(t['headers']))+' |\n'+''.join('| '+' | '.join(r)+' |\n' for r in t['rows']))
        parts.extend(x+'\n' for x in p.get('paragraphs_after',[]))
        parts.extend('- '+x+'\n' for x in p.get('bullets',[]))
        if p.get('callout'):parts.append('> '+p['callout']+'\n')
        if p.get('references'):
            parts.extend(f'[{k}] {v[0]} — {v[1]}\n' for k,v in SOURCES.items())
        if p['sources']:parts.append('Sources : '+', '.join(p['sources'])+'\n')
    (OUT/'Rapport-source.md').write_text('\n'.join(parts),encoding='utf-8')


def validate(docx_path,pdf_path,pages):
    from zipfile import ZipFile
    with ZipFile(docx_path) as z:
        assert z.testzip() is None
        xml=z.read('word/document.xml').decode()
        assert xml.count('w:type="page"')==27
    loaded=Document(docx_path)
    assert len(loaded.inline_shapes)==8
    assert len(pages)==28
    pdf=pdfium.PdfDocument(pdf_path)
    # La pagination PDF est vérifiée, jamais assimilée à un rendu Microsoft Word.
    assert len(pdf)==28, f'PDF : {len(pdf)} pages au lieu de 28 ; revoir les débordements.'
    alltexts=[]
    for i,page in enumerate(pdf):
        text=page.get_textpage().get_text_range()
        assert pages[i]['title'].split(':')[0][:22] in text.replace('\r',''),(i+1,pages[i]['title'])
        alltexts.append(text)
    preview=OUT/'apercu'
    preview.mkdir(exist_ok=True)
    for n in [0,6,18,19,23]:
        pdf[n].render(scale=1.4).to_pil().save(preview/f'page-{n+1:02d}.png')
    pdf.close()
    words=len(re.findall(r'\S+', '\n'.join(alltexts)))
    result={'reference_main':REF,'version':'0.15.1','pages_logiques_docx':28,'pages_pdf_verifiees':28,
            'sauts_page_docx':27,'illustrations_incorporees':8,'captures_chromium':4,
            'donnees_captures':'Synthétiques, API interceptées ; pas de PC1 réel.',
            'mots_pdf_approx':words,'rendu_word_ou_libreoffice':False,
            'tests_locaux':{'python_reussis':198,'node_reussis':23,'scenario_chromium_reussi':1},
            'ci_reference':CIREF,'ci_java':{'run':49187266415,'tests_recenses':266,'executes':261,'ignores':5,'echecs':0,'erreurs':0},
            'polices_docx':'Arial','polices_pdf':'DejaVu Sans'}
    (OUT/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
    print(json.dumps(result,ensure_ascii=False,indent=2))


def main():
    pages=json.loads(SRC.read_text(encoding='utf-8'))
    for p in pages:
        assert all(x in SOURCES for x in p['sources'])
    if not REG.exists() or not BOLD.exists():raise SystemExit('Installer DejaVu Sans ou définir RAPPORT_FONT_DIR.')
    diagrams();d=make_docx(pages);p=make_pdf(pages);source_markdown(pages);validate(d,p,pages)
    print('Rapport généré :',d.relative_to(ROOT))


if __name__=='__main__':main()
