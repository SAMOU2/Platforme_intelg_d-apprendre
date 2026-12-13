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
  const page=await context.newPage(),erreurs=[];page.on('pageerror',e=>erreurs.push(e.message));
  await page.route('https://pc1.test/**',async route=>{
    const url=new URL(route.request().url());
    if(url.pathname.startsWith('/api/')){
      let body={};try{body=route.request().postDataJSON()||{};}catch{}
      let data={},status=200;
      if(url.pathname==='/api/auth/connexion'){status=202;data={identifiant:'test-challenge',message:'Code de test envoyé'};}
      else if(url.pathname==='/api/auth/code')data={jeton:'session-synthetique',nom:'Camille Test',email:'test@example.test',role,expireLe:'2030-01-01T12:00:00Z'};
      else if(url.pathname==='/api/admin/comptes')data={total:16,enAttente:3,acceptes:13,taille:20,page:1,comptes:[]};
      else if(body.action==='bilan-parcours')data=bilan;
      else if(body.action==='contenus')data={niveau:{titre:'Les collections'},blocs:[{type:'COURS',contenu:'Un cours de test, à lire sur téléphone.'}],exercices:[{id:8,enonce:'Écrivez votre réponse.',version:1,reponse:'Brouillon sur PC1'}]};
      else if(body.action==='sauver-exercice')data={version:2};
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
  return {page,context,erreurs};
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
      const {page,context,erreurs}=await ouvrir(browser,role);
      for(const largeur of [320,390,768,1280]){
        await page.setViewportSize({width:largeur,height:844});
        assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true,`Login déborde à ${largeur}px`);
      }
      await page.setViewportSize({width:390,height:844});
      if(process.env.IHM_MOBILE_CAPTURES && role==='APPRENANT'){
        await fs.mkdir(process.env.IHM_MOBILE_CAPTURES,{recursive:true});
        await page.screenshot({path:path.join(process.env.IHM_MOBILE_CAPTURES,'connexion.png'),fullPage:true});
      }
      await connecter(page);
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
      }
      assert.deepEqual(erreurs,[]);await context.close();
    }
  }finally{await browser.close();}
});
