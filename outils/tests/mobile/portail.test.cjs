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
    addEventListener(n,fn){this.handlers[n]=fn;} setAttribute(n,v){this.attributes[n]=v;} getAttribute(n){return this.attributes[n]??null;} removeAttribute(n){delete this.attributes[n];} focus(){}
    querySelector(tag){return this.children.find(n=>n.tag===tag) || new Node(tag);}
  }
  const nodes=new Map();const get=id=>{if(!nodes.has(id))nodes.set(id,new Node());return nodes.get(id);};
  const calls=[];let response=()=>({ok:true,status:200,json:async()=>({})});
  const c=vm.createContext({document:{getElementById:get,createElement:t=>new Node(t),createElementNS:(ns,t)=>new Node(t)},location:{href:`https://pc1.test/mobile/?role=${role}`},URL,AbortSignal,confirm:()=>true,window:{addEventListener(){}},fetch:async(...args)=>{calls.push(args);return response(...args);}});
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
