/* Recette Chromium sur données synthétiques : aucun accès à PC1 ni vrai compte.
   Dépendances de recette uniquement : voir docs/portail-mobile.md. */
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs/promises');
const path=require('node:path');
const {chromium}=require('playwright-core');
const moduleChromium=require('@sparticuz/chromium');
const binaire=moduleChromium.default || moduleChromium;
const racine=path.resolve(__dirname,'../../../src/main/resources/fr/ihm2026/mobile');
const types={'.html':'text/html','.js':'text/javascript','.css':'text/css','.svg':'image/svg+xml','.webmanifest':'application/manifest+json'};
const bilan={valides:2,total:6,niveaux:[{id:11,rang:1,titre:'Premiers programmes',etat:'VALIDE'},{id:12,rang:2,titre:'Les collections',etat:'EN_COURS'}],reprise:{niveau_id:12}};
async function ouvrir(browser,role,width=390){
  const context=await browser.newContext({viewport:{width,height:844},isMobile:width<600,deviceScaleFactor:1});
  const page=await context.newPage(),erreurs=[],requetes=[];page.on('pageerror',e=>erreurs.push(e.message));
  await page.route('https://pc1.test/**',async route=>{
    const url=new URL(route.request().url());
    if(url.pathname.startsWith('/api/')){
      let body={};try{body=route.request().postDataJSON()||{};}catch{}
      requetes.push({url:url.pathname,body});
      let data={},status=200;
      if(url.pathname==='/api/auth/connexion'){status=202;data={identifiant:'test-challenge',message:'Code de test envoyé'};}
      else if(url.pathname==='/api/auth/code')data={jeton:'session-synthetique',nom:'Camille Test',email:'test@example.test',role,expireLe:'2030-01-01T12:00:00Z'};
      else if(url.pathname==='/api/admin/comptes')data={total:16,enAttente:3,acceptes:13,taille:20,page:1,comptes:[]};
      else if(body.action==='bilan-parcours')data=bilan;
      else if(body.action==='contenus')data={niveau:{titre:'Les collections'},blocs:[{type:'COURS',contenu:'Un cours de test, à lire sur téléphone.'}],exercices:[{id:8,enonce:'Écrivez votre réponse.',version:1,reponse:'Brouillon sur PC1'}]};
      else if(body.action==='sauver-exercice')data={version:2};
      else if(body.action==='preparation-test')data={niveau:{titre:'Les collections',rang:2,cours_pret:true,exercice_pret:true,test_pret:true,periode_ouverte:true},regles:[{duree_minutes:30,tentatives_max:3}],historique:[{id:27,statut:'EN_COURS',numero:1}]};
      else if(body.action==='commencer')data={id:27,revision:'revision-initiale',secondesRestantes:0,dureeMinutes:30,questions:[{id:1,type:'REPONSE_COURTE',enonce:'Expliquez une collection.'},{id:2,type:'QCM',enonce:'Choisissez une collection.',propositions:[{id:20,texte:'Une liste'},{id:21,texte:'Un nombre'}]}],reponses:{1:'Réponse déjà enregistrée sur PC1'},code:'x = 1'};
      else if(body.action==='sauvegarder-tentative')data={ok:true,revision:'revision-sauvee'};
      else if(body.action==='soumettre')data={ok:true};
      else if(url.pathname==='/api/auth/inscription')data={message:'Demande de compte enregistrée sur PC1.'};
      else if(url.pathname==='/api/auth/activation')data={message:'Compte activé. Connectez-vous.'};
      else if(url.pathname==='/api/auth/mot-de-passe/demande')data={message:'Si le compte est éligible, un code a été transmis.'};
      else if(url.pathname==='/api/auth/mot-de-passe/confirmer')data={message:'Mot de passe modifié. Reconnectez-vous.'};
      else if(body.action==='mes-apprenants')data=[{nom:'Élève Test',a_corriger:2,niveaux_valides:1}];
      else if(body.action==='demandes-recues')data=[];
      else if(body.action==='copies-page')data={page:1,pages:1,copies:[]};
      else if(body.action==='catalogue-tests')data=[];
      return route.fulfill({status,contentType:'application/json',body:JSON.stringify(data)});
    }
    const fichier=url.pathname==='/mobile/'?'index.html':path.basename(url.pathname);
    try{return route.fulfill({contentType:types[path.extname(fichier)],body:await fs.readFile(path.join(racine,fichier))});}
    catch{return route.fulfill({status:404,body:''});}
  });
  await page.goto(`https://pc1.test/mobile/?role=${role}`);
  return {page,context,erreurs,requetes};
}
async function connecter(page){
  await page.getByLabel('Adresse e-mail',{exact:true}).fill('test@example.test');
  await page.getByLabel('Mot de passe',{exact:true}).fill('secret-synthetique');
  await page.getByRole('button',{name:'Accéder à mon espace'}).click();
  await page.getByLabel('Code de vérification',{exact:true}).fill('123456');
  await page.getByRole('button',{name:'Confirmer ma connexion'}).click();
  await page.getByRole('heading',{name:'Bonjour, Camille.'}).waitFor();
}
test('navigation mobile, vrais rendus Chromium, MFA et sauvegarde — fixtures seulement',async()=>{
  // Paquet Chromium Linux autonome ; bibliothèques de recette uniquement.
  const bibliotheques=path.resolve(path.dirname(require.resolve('@sparticuz/chromium')),'../bin/al2023.tar.br');
  await moduleChromium.inflate(bibliotheques);
  process.env.LD_LIBRARY_PATH=path.join(require('node:os').tmpdir(),'al2023','lib')+(process.env.LD_LIBRARY_PATH?':'+process.env.LD_LIBRARY_PATH:'');
  const args=binaire.args.filter(a=>!['--disable-web-security','--allow-running-insecure-content'].includes(a));
  const browser=await chromium.launch({args,executablePath:await binaire.executablePath(),headless:true});
  try{
    for(const role of ['APPRENANT','ENSEIGNANT','ADMINISTRATEUR']){
      const {page,context,erreurs,requetes}=await ouvrir(browser,role);
      for(const largeur of [320,390,768,1280]){
        await page.setViewportSize({width:largeur,height:844});
        assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true,`Login déborde à ${largeur}px`);
      }
      await page.setViewportSize({width:390,height:844});
      assert.equal(await page.locator('#email').evaluate(n=>getComputedStyle(n).fontSize),'16px');
      const interrupteur=await page.locator('#faire-confiance').boundingBox();assert.ok(interrupteur.width>=44 && interrupteur.height>=28);
      await page.locator('#faire-confiance').focus();await page.keyboard.press('Space');
      assert.equal(await page.locator('#faire-confiance').isChecked(),true);
      await page.keyboard.press('Space');assert.equal(await page.locator('#faire-confiance').isChecked(),false);

      if(process.env.IHM_MOBILE_CAPTURES && role==='APPRENANT'){
        await fs.mkdir(process.env.IHM_MOBILE_CAPTURES,{recursive:true});
        await page.screenshot({path:path.join(process.env.IHM_MOBILE_CAPTURES,'connexion.png'),fullPage:true});
      }
      await page.locator('.apparence summary').click();
      await page.locator('#couleur-interface').fill('#ffff00');
      await page.locator('#couleur-interface').dispatchEvent('change');
      assert.equal(await page.evaluate(()=>localStorage.getItem('ihm.mobile.couleur.v1')),'#ffff00');
      assert.match(await page.locator('html').evaluate(n=>n.style.getPropertyValue('--accent')),/hsl/);
      await page.reload();
      assert.equal(await page.locator('#couleur-interface').inputValue(),'#ffff00');
      await page.locator('.apparence summary').click();
      await page.getByRole('button',{name:'Rétablir le prune',exact:true}).click();
      assert.equal(await page.evaluate(()=>localStorage.getItem('ihm.mobile.couleur.v1')),null);
      assert.equal(await page.locator('#couleur-interface').inputValue(),'#78385f');
      await page.locator('.apparence summary').click();
      await connecter(page);
      let terminerChargement;const attenteChargement=new Promise(r=>{terminerChargement=r});
      const ralentir=async route=>{await attenteChargement;await route.fallback()};
      await page.route('https://pc1.test/api/**',ralentir);
      await page.getByRole('navigation').getByRole('button',{name:'Accueil',exact:true}).click();
      await page.locator('#squelette').waitFor({state:'visible'});
      assert.equal(await page.locator('#lecture').isVisible(),false);
      assert.equal(await page.locator('#squelette').getAttribute('aria-hidden'),'true');
      assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
      await page.emulateMedia({reducedMotion:'reduce'});
      assert.equal(await page.locator('.squelette-bloc').first().evaluate(n=>getComputedStyle(n).animationName),'none');
      terminerChargement();
      await page.locator('#squelette').waitFor({state:'hidden'});
      assert.equal(await page.locator('#lecture').isVisible(),true);
      await page.unroute('https://pc1.test/api/**',ralentir);
      await page.emulateMedia({reducedMotion:'no-preference'});

      if(process.env.IHM_MOBILE_CAPTURES && role==='APPRENANT') await page.screenshot({path:path.join(process.env.IHM_MOBILE_CAPTURES,'tableau-de-bord.png'),fullPage:true});
      await page.locator('[aria-current="page"]').waitFor();
      assert.equal(await page.getByRole('navigation').getByRole('button').count(),4);
      assert.equal(await page.getByRole('navigation').locator('[aria-current="page"]').innerText(),'Accueil');
      assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
      const nav=await page.getByRole('navigation').boundingBox();assert.ok(nav.y>700,'Navigation mobile en bas de l’écran');
      if(role==='APPRENANT'){
        await page.getByRole('button',{name:'Reprendre mon parcours'}).first().click();
        await page.getByRole('heading',{name:'Les collections',exact:true}).waitFor();
        assert.equal(await page.getByRole('navigation').locator('[aria-current="page"]').innerText(),'Parcours');
        await page.getByRole('textbox',{name:'Votre réponse à cet exercice'}).fill('Réponse sur téléphone');
        await page.getByRole('button',{name:'Enregistrer sur PC1'}).click();
        await page.getByText('Enregistré sur PC1.',{exact:false}).waitFor();
        await page.getByRole('button',{name:'Consulter les consignes du test'}).click();
        await page.getByRole('heading',{name:'Avant de commencer'}).waitFor();
        assert.equal(requetes.filter(r=>r.body.action==='commencer').length,0);
        await page.getByRole('button',{name:'Reprendre ma tentative',exact:true}).click();
        await page.getByRole('heading',{name:'Mon évaluation',exact:true}).waitFor();
        assert.equal(await page.getByRole('textbox',{name:'Votre réponse à la question 1',exact:true}).inputValue(),'Réponse déjà enregistrée sur PC1');
        await page.getByText('Le temps conseillé est écoulé.',{exact:false}).waitFor();
        assert.equal(requetes.filter(r=>r.body.action==='soumettre').length,0,'Pas de soumission à expiration');
        await page.getByRole('button',{name:'Soumettre à mon enseignant'}).click();
        await page.getByText('Questions à compléter : 2.',{exact:false}).waitFor();
        assert.equal(requetes.filter(r=>r.body.action==='soumettre').length,0);
        await page.getByRole('radio',{name:'Une liste',exact:true}).check();
        await page.getByText('Enregistré sur PC1. Vous pouvez reprendre sur un autre appareil.',{exact:true}).waitFor();
        const sauvegarde=requetes.filter(r=>r.body.action==='sauvegarder-tentative').at(-1);assert.equal(sauvegarde.body.revision,'revision-initiale');assert.equal(sauvegarde.body.reponses['2'],20);
        page.once('dialog',d=>d.accept());await page.getByRole('button',{name:'Soumettre à mon enseignant'}).click();
        await page.getByText('Copie transmise à votre enseignant.',{exact:false}).waitFor();
        const envoi=requetes.find(r=>r.body.action==='soumettre');assert.equal(envoi.body.revision,'revision-sauvee');assert.equal(envoi.body.code,'x = 1');

      }
      assert.deepEqual(erreurs,[]);await context.close();
    }
    const {page,context,erreurs,requetes}=await ouvrir(browser,'APPRENANT',390);
    assert.equal(await page.getByRole('button',{name:'Créer un compte',exact:true}).count(),0);
    await page.getByLabel('Faire confiance à ce téléphone pendant 2 jours',{exact:true}).check();
    assert.equal(await page.getByLabel('Faire confiance à ce téléphone pendant 2 jours',{exact:true}).isChecked(),true);
    await page.getByRole('button',{name:'Activer avec mon PIN',exact:true}).click();
    await page.getByLabel('E-mail du compte à activer',{exact:true}).fill('test@example.test');
    await page.getByLabel('PIN d’activation',{exact:true}).fill('12345678');
    await page.getByRole('button',{name:'Activer mon compte',exact:true}).click();
    await page.getByText('Compte activé. Connectez-vous.',{exact:true}).waitFor();
    await page.getByRole('button',{name:'Mot de passe oublié ?',exact:true}).click();
    await page.getByLabel('E-mail du compte à récupérer',{exact:true}).fill('test@example.test');
    await page.getByRole('button',{name:'Demander un code de récupération',exact:true}).click();
    await page.getByLabel('Code de récupération à 8 chiffres',{exact:true}).fill('12345678');
    await page.getByLabel('Nouveau mot de passe',{exact:true}).fill('nouveau-secret-test');
    await page.getByLabel('Confirmer le nouveau mot de passe',{exact:true}).fill('nouveau-secret-test');
    await page.getByRole('button',{name:'Enregistrer mon nouveau mot de passe',exact:true}).click();
    await page.getByText('Mot de passe modifié. Reconnectez-vous.',{exact:true}).waitFor();
    assert.deepEqual(erreurs,[]);await context.close();
  }finally{await browser.close();}
});
