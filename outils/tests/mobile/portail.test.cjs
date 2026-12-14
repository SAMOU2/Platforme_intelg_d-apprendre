const {test} = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');
const source = fs.readFileSync(path.resolve(__dirname,'../../../src/main/resources/fr/ihm2026/mobile/app.js'),'utf8');
function environnement(role='APPRENANT') {
  class Node {
    constructor(tag='div'){this.tag=tag;this.children=[];this.handlers={};this.value='';this.hidden=false;this.textContent='';this.attributes={};}
    append(n){this.children.push(n);} replaceChildren(...nodes){this.children=nodes;}
    addEventListener(n,fn){this.handlers[n]=fn;} setAttribute(n,v){this.attributes[n]=v;} getAttribute(n){return this.attributes[n]??null;} removeAttribute(n){delete this.attributes[n];} focus(){} scrollIntoView(){}
    querySelector(tag){return this.children.find(n=>n.tag===tag) || new Node(tag);}
  }
  const nodes=new Map();const get=id=>{if(!nodes.has(id))nodes.set(id,new Node());return nodes.get(id);};
  const temporisations=new Map();let timer=0;
  const calls=[];let response=()=>({ok:true,status:200,json:async()=>({})});
  const c=vm.createContext({document:{documentElement:{style:{setProperty(){}}},getElementById:get,createElement:t=>new Node(t),createElementNS:(ns,t)=>new Node(t)},location:{href:`https://pc1.test/mobile/?role=${role}`},URL,AbortSignal,TextEncoder,setTimeout:fn=>{temporisations.set(++timer,fn);return timer;},clearTimeout:id=>temporisations.delete(id),setInterval:()=>++timer,clearInterval:()=>{},confirm:()=>true,window:{addEventListener(){}},fetch:async(...args)=>{calls.push(args);return response(...args);}});
  vm.runInContext(source,c);
  return {c,get,calls,setResponse:r=>{response=r;},run:s=>vm.runInContext(s,c)};
}
test('le QR de rôle ne crée pas de session',async()=>{
  const e=environnement();await assert.rejects(e.run("pedagogie('niveaux',{langage:'java'})"),/Connectez/);assert.equal(e.calls.length,0);
});
test('un compte du mauvais rôle est révoqué, pas ouvert',async()=>{
  const e=environnement();await assert.rejects(e.run("ouvrirSession({jeton:'secret-test',role:'ADMINISTRATEUR',nom:'Test'})"),/Ce QR/);
  assert.equal(e.run('jeton'),null);assert.equal(e.calls[0][0],'/api/auth/deconnexion');assert.equal(e.calls[0][1].headers.Authorization,'Bearer secret-test');
});
test('requêtes pédagogiques de même origine avec Bearer et sans cookie',async()=>{
  const e=environnement();e.run("jeton='session-test'");await e.run("pedagogie('contenus',{langage:'java',niveau:3})");
  const [url,options]=e.calls[0];assert.equal(url,'/api/pedagogie');assert.equal(options.credentials,'omit');assert.equal(options.cache,'no-store');assert.equal(options.headers.Authorization,'Bearer session-test');assert.equal(JSON.parse(options.body).niveau,3);
});
test('conflit desktop/mobile : réponse saisie conservée, jamais marquée sauvée',async()=>{
  const e=environnement();e.run("jeton='session-test'");e.setResponse(()=>({ok:true,status:200,json:async()=>({niveau:{titre:'Java'},blocs:[],exercices:[{id:7,enonce:'Exercice',reponse:'Original',version:2}]})}));
  const vue=await e.run("contenu('java',1)");const s=vue.children.find(n=>n.tag==='section');const champ=s.children.find(n=>n.tag==='textarea');champ.value='Ma réponse';champ.handlers.input();assert.equal(e.run('modifications.size'),1);
  e.setResponse(()=>({ok:false,status:409,json:async()=>({erreur:'Réponse modifiée dans une autre fenêtre.'})}));
  const sauver=s.children.find(n=>n.tag==='button');await sauver.handlers.click();
  assert.equal(champ.value,'Ma réponse');assert.equal(e.run('modifications.size'),1);assert.match(e.get('etat').textContent,/autre fenêtre/);
});
test('déconnexion : révocation du vrai jeton et nettoyage mémoire',async()=>{
  const e=environnement();e.run("jeton='session-test'");await e.get('sortir').handlers.click();
  assert.equal(e.calls[0][0],'/api/auth/deconnexion');assert.equal(e.calls[0][1].headers.Authorization,'Bearer session-test');assert.equal(e.run('jeton'),null);assert.equal(e.get('lecture').children.length,0);
});
test('les contenus non fiables sont du texte, pas du HTML',()=>{
  const e=environnement();const n=e.run("element('pre','<img src=x onerror=alert(1)>')");assert.equal(n.textContent,'<img src=x onerror=alert(1)>');assert.equal(n.children.length,0);
});
test('réponse réseau tardive après déconnexion ne réaffiche pas les données',async()=>{
  const e=environnement();e.run("jeton='session-test'");let finir;e.setResponse(()=>new Promise(resolve=>{finir=resolve;}));const requete=e.run("pedagogie('copies-page')");e.run('reinitialiser()');finir({ok:true,status:200,json:async()=>({copies:[]})});await assert.rejects(requete,/Session changée/);
});
test('connexion : mot de passe effacé, pas de session avant code e-mail',async()=>{
  const e=environnement();e.get('email').value='a@example.test';e.get('secret').value='secret-non-reel';
  e.setResponse(()=>({ok:true,status:202,json:async()=>({identifiant:'challenge-test',message:'Code envoyé'})}));
  await e.get('identifiants').handlers.submit({preventDefault(){},currentTarget:e.get('identifiants')});
  assert.equal(e.get('secret').value,'');assert.equal(e.run('jeton'),null);assert.equal(e.run('challenge'),'challenge-test');assert.equal(e.calls[0][1].headers.Authorization,undefined);
});
test('sauvegarde confirmée : version PC1 réutilisée à la sauvegarde suivante',async()=>{
  const e=environnement();e.run("jeton='session-test'");e.setResponse(()=>({ok:true,status:200,json:async()=>({niveau:{titre:'Java'},blocs:[],exercices:[{id:7,enonce:'Exercice',reponse:'Original',version:2}]})}));
  const vue=await e.run("contenu('java',1)");const s=vue.children.find(n=>n.tag==='section'),champ=s.children.find(n=>n.tag==='textarea'),sauver=s.children.find(n=>n.tag==='button');
  champ.value='Nouvelle réponse';champ.handlers.input();e.setResponse(()=>({ok:true,status:200,json:async()=>({version:3})}));await sauver.handlers.click();assert.equal(e.run('modifications.size'),0);
  champ.value='Encore modifiée';champ.handlers.input();await sauver.handlers.click();const body=JSON.parse(e.calls.at(-1)[1].body);assert.equal(body.version,3);assert.equal(body.reponse,'Encore modifiée');
});
test('accueil apprenant : compteurs calculés depuis les bilans, pas des valeurs décoratives',async()=>{
  const e=environnement();e.run("jeton='test';compte={nom:'Test',role:'APPRENANT'}");
  e.setResponse((url,options)=>{const d=JSON.parse(options.body),java=d.langage==='java';return {ok:true,status:200,json:async()=>({total:java?4:2,valides:java?3:0,reprise:java?{niveau_id:4}:null})};});
  const vue=await e.run('tableauDeBord()');const stats=vue.children.find(n=>n.className==='grille-stats');
  assert.deepEqual(stats.children.map(n=>n.children.find(c=>c.className==='valeur').textContent),['3','8','1']);
  assert.equal(e.calls.length,3);
});
test('navigation annulée avec réponse non sauvée : conserve la vue et l’onglet',async()=>{
  const e=environnement();e.run("jeton='test';modifications.add({})");e.c.confirm=()=>false;
  const resultat=await e.run("charger(async()=>element('div','Nouvelle vue'))");assert.equal(resultat,false);assert.equal(e.get('lecture').children.length,0);assert.equal(e.run('modifications.size'),1);
});
test('échec de chargement : état d’erreur accessible, aucune progression inventée',async()=>{
  const e=environnement();e.run("jeton='test'");const resultat=await e.run("charger(async()=>{throw new Error('PC1 indisponible')})");
  assert.equal(resultat,false);assert.equal(e.get('etat').attributes['data-type'],'erreur');assert.equal(e.get('lecture').attributes['aria-busy'],'false');
});
test('mot de passe nouveau : confirmation, longueur et limite UTF-8',()=>{
  const e=environnement();assert.throws(()=>e.run("verifierNouveauSecret('trop-court','trop-court')"),/12 caractères/);
  assert.throws(()=>e.run("verifierNouveauSecret('secret-long-123','autre-secret-123')"),/correspondent/);
  assert.throws(()=>e.run("verifierNouveauSecret('é'.repeat(40),'é'.repeat(40))"),/72 octets/);
  assert.doesNotThrow(()=>e.run("verifierNouveauSecret('secret-long-123','secret-long-123')"));
});
test('confiance explicite : cookie même origine, aucun jeton dans le corps et oubli serveur',async()=>{
  const e=environnement();e.get('faire-confiance').checked=true;e.get('secret').value='secret-long-123';
  e.setResponse(()=>({ok:true,status:200,json:async()=>({identifiant:'challenge',message:'Code envoyé'})}));
  await e.get('identifiants').handlers.submit({preventDefault(){},currentTarget:e.get('identifiants')});
  const body=JSON.parse(e.calls[0][1].body);assert.equal(body.utiliserConfianceNavigateur,true);assert.equal(body.jetonConfiance,undefined);assert.equal(e.calls[0][1].credentials,'same-origin');
  e.setResponse(()=>({ok:true,status:200,json:async()=>({message:'Téléphone oublié'})}));
  await e.get('oublier-telephone').handlers.click();assert.equal(e.get('faire-confiance').checked,false);assert.equal(JSON.parse(e.calls[1][1].body).navigateur,true);
});
test('récupération de compte : réponse neutre, étape code, aucun accès automatique',async()=>{
  const e=environnement();e.run("afficherGestion('recuperer')");e.get('recuperation-email').value='inconnu@example.test';
  e.setResponse(()=>({ok:true,status:202,json:async()=>({message:'Si le compte est éligible, un code a été transmis.'})}));
  await e.get('recuperer').handlers.submit({preventDefault(){},currentTarget:e.get('recuperer')});
  assert.equal(e.calls[0][0],'/api/auth/mot-de-passe/demande');assert.equal(e.get('reinitialiser').hidden,false);assert.match(e.get('etat').textContent,/Si le compte/);assert.equal(e.run('jeton'),null);
});
test('consulter les consignes ne démarre aucune tentative',async()=>{
  const e=environnement();e.run("jeton='test'");e.setResponse(()=>({ok:true,status:200,json:async()=>({niveau:{titre:'Niveau',rang:1,cours_pret:true,exercice_pret:true,test_pret:true,periode_ouverte:true},regles:[{duree_minutes:45,tentatives_max:3}],historique:[]})}));
  await e.run("preparerEvaluation('java',1)");assert.equal(e.calls.length,1);assert.equal(JSON.parse(e.calls[0][1].body).action,'preparation-test');
});
test('durée expirée : avertissement seulement et questions manquantes numérotées',()=>{
  const e=environnement();assert.equal(e.run('secondesEvaluation(60,1000,121000)'),0);
  const manquantes=e.run("questionsManquantes([{id:1},{id:2},{id:3}],{1:' ',2:34})");assert.equal(JSON.stringify(manquantes),'[1,3]');
});
test('évaluation incomplète : pas de soumission, retour à la première question vide',async()=>{
  const e=environnement();e.run("jeton='test'");e.setResponse(()=>({ok:true,status:200,json:async()=>({id:1,revision:'r1',secondesRestantes:0,questions:[{id:10,type:'REPONSE_COURTE',enonce:'Une question'},{id:11,type:'REPONSE_COURTE',enonce:'Autre question'}],reponses:{10:'Déjà répondu'}})}));
  const vue=await e.run("ouvrirEvaluation('java',1,1)");const stop=vue.activer();const commandes=vue.children.find(n=>n.className==='commandes-evaluation');
  await commandes.children.find(n=>n.textContent==='Soumettre à mon enseignant').handlers.click();
  assert.equal(e.calls.length,1);assert.match(e.get('etat').textContent,/Questions à compléter : 2/);
  const cartes=vue.children.find(n=>n.className==='questions-evaluation').children.filter(n=>n.tag==='section');assert.equal(cartes[0].hidden,true);assert.equal(cartes[1].hidden,false);stop();
});

test('sans consentement : confiance désactivée et échec oubli signalé sans confirmation trompeuse',async()=>{
  const e=environnement();e.get('faire-confiance').checked=false;e.get('secret').value='secret-long-123';
  e.setResponse(()=>({ok:true,status:200,json:async()=>({identifiant:'challenge',message:'Code envoyé'})}));
  await e.get('identifiants').handlers.submit({preventDefault(){},currentTarget:e.get('identifiants')});
  assert.equal(JSON.parse(e.calls[0][1].body).utiliserConfianceNavigateur,false);
  e.get('faire-confiance').checked=true;e.setResponse(()=>{throw new Error('Réseau indisponible')});
  await e.get('oublier-telephone').handlers.click();assert.equal(e.get('faire-confiance').checked,true);assert.equal(e.get('etat').attributes['data-type'],'erreur');assert.equal(e.get('oublier-telephone').disabled,false);
});

test('squelette pendant le chargement, puis contenu réel sans délai artificiel',async()=>{
  const e=environnement();e.run("jeton='test';globalThis.attente=charger(()=>new Promise(resolve=>globalThis.fin=resolve))");
  assert.equal(e.get('squelette').hidden,false);assert.equal(e.get('lecture').hidden,true);assert.equal(e.get('lecture').attributes['aria-busy'],'true');
  e.run("fin(element('div','Contenu PC1'))");assert.equal(await e.run('attente'),true);
  assert.equal(e.get('squelette').hidden,true);assert.equal(e.get('lecture').hidden,false);assert.equal(e.get('lecture').children[0].textContent,'Contenu PC1');
});
test('échec : masque le squelette sans détruire le brouillon précédent',async()=>{
  const e=environnement();e.run("jeton='test';element('textarea','Brouillon', $('lecture'))");
  const ancien=e.get('lecture').children[0];
  await e.run("charger(async()=>{throw new Error('PC1 indisponible')})");
  assert.equal(e.get('squelette').hidden,true);assert.equal(e.get('lecture').hidden,false);assert.equal(e.get('lecture').children[0],ancien);
});
test('chargements concurrents et déconnexion : un résultat tardif ne retire pas le squelette courant',async()=>{
  const e=environnement();e.run("jeton='test';globalThis.p1=charger(()=>new Promise(r=>globalThis.fin1=r));globalThis.p2=charger(()=>new Promise(r=>globalThis.fin2=r))");
  e.run("fin1(element('div','Ancien'))");await e.run('p1');assert.equal(e.get('squelette').hidden,false);
  e.run('reinitialiser()');assert.equal(e.get('squelette').hidden,true);
  e.run("fin2(element('div','Tardif'))");assert.equal(await e.run('p2'),false);assert.equal(e.get('lecture').children.length,0);assert.equal(e.get('squelette').hidden,true);
});

test('personnalisation : hexadécimal strict uniquement et stockage facultatif',()=>{
  const e=environnement();for(const valeur of ['red','#fff','url(x)','#123456;display:none',null])assert.equal(e.run(`couleurValide(${JSON.stringify(valeur)})`),false);
  assert.equal(e.run("appliquerCouleur('#ffff00')"),true);assert.equal(e.get('couleur-interface').value,'#ffff00');
  e.run("memoriserCouleur('#123456')");assert.match(e.get('etat-couleur').textContent,/ne permet pas/);
});
