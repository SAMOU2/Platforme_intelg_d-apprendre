const $ = id => document.getElementById(id);
const roles = {APPRENANT: 'Apprenant', ENSEIGNANT: 'Enseignant', ADMINISTRATEUR: 'Administrateur'};
const demandeRole = new URL(location.href).searchParams.get('role');
const roleAttendu = Object.hasOwn(roles, demandeRole) ? demandeRole : null;
let jeton = null, compte = null, challenge = null, generation = 0;
const modifications = new Set();
$('role').textContent = roleAttendu ? `Poste ${roles[roleAttendu]} — vos droits seront vérifiés par PC1.` : 'Connectez-vous pour retrouver votre espace.';
function message(texte, type = 'information') { $('etat').textContent = texte; $('etat').setAttribute('data-type', type); }
const dessins = {
  accueil:'M3 10 12 3l9 7v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1Z',
  parcours:'M3 4h6a4 4 0 0 1 3 2 4 4 0 0 1 3-2h6v15h-6a4 4 0 0 0-3 2 4 4 0 0 0-3-2H3Zm9 2v15',
  copies:'M7 3h10v4H7ZM5 5H3v16h18V5h-2M7 12h10M7 16h7',
  personnes:'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8M22 21v-2a4 4 0 0 0-3-4M16 3a4 4 0 0 1 0 8',
  profil:'M20 21v-2a7 7 0 0 0-14 0v2M13 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8',
  demandes:'M4 4h16v13H8l-4 4Zm4 5h8m-8 4h5',
  progres:'M3 17 9 11l4 4 8-11M15 4h6v6',
  securite:'M12 2 3 6v6c0 5 9 10 9 10s9-5 9-10V6Zm-4 10 3 3 5-6'
};
function icone(nom, parent) {
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  svg.setAttribute('viewBox', '0 0 24 24'); svg.setAttribute('class', 'icone'); svg.setAttribute('aria-hidden', 'true');
  const trace = document.createElementNS('http://www.w3.org/2000/svg', 'path'); trace.setAttribute('d', dessins[nom] || dessins.accueil);
  svg.append(trace); if (parent) parent.append(svg); return svg;
}
function pastille(texte, parent) { const n = element('span', texte, parent); n.className = 'pastille'; n.setAttribute('data-statut', texte); return n; }
function statistique(parent, valeur, libelle, dessin) {
  const s = section('', parent); s.className = 'stat'; icone(dessin, s);
  element('strong', String(valeur), s).className = 'valeur'; element('span', libelle, s).className = 'libelle';
}
function navigation(parent, texte, dessin, produire) {
  const b = bouton(parent, '', async () => {
    if (await charger(produire)) {
      $('lecture').focus({preventScroll:true});
    }
  });
  b.setAttribute('data-navigation', texte);
  icone(dessin,b); element('span',texte,b); return b;
}

function element(tag, texte, parent) {
  const n = document.createElement(tag); if (texte !== undefined) n.textContent = texte;
  if (parent) parent.append(n); return n;
}
function bouton(parent, texte, action) {
  const b = element('button', texte, parent); b.type = 'button';
  b.addEventListener('click', async () => { b.disabled = true; try { await action(); } catch (e) { message(e.message, 'erreur'); } finally { b.disabled = false; } });
  return b;
}
async function api(route, corps, methode = corps === undefined ? 'GET' : 'POST', authentifie = true) {
  const courant = jeton;
  if (authentifie && !courant) throw new Error('Connectez-vous pour continuer.');
  const headers = {'Accept': 'application/json'};
  if (corps !== undefined) headers['Content-Type'] = 'application/json';
  if (authentifie) headers.Authorization = `Bearer ${courant}`;
  let reponse;
  try { reponse = await fetch(route, {method: methode, headers, body: corps === undefined ? undefined : JSON.stringify(corps), cache: 'no-store', credentials: 'omit', signal: AbortSignal.timeout(30000)}); }
  catch { throw new Error('PC1 ne répond pas. Vérifiez votre connexion/VPN. Une sauvegarde interrompue doit être vérifiée avant de réessayer.'); }
  if (authentifie && courant !== jeton) throw new Error('Session changée.');
  let donnees;
  try { donnees = reponse.status === 204 ? {} : await reponse.json(); }
  catch { throw new Error('Réponse de PC1 illisible. Vérifiez le service HTTPS ou le proxy.'); }
  if (!reponse.ok) throw new Error(reponse.status === 401 ? 'Session expirée ou identifiants invalides. Copiez toute réponse non enregistrée avant de vous reconnecter.' : (donnees.message || donnees.erreur || 'Opération refusée par PC1.'));
  return donnees;
}
const pedagogie = (action, donnees = {}) => api('/api/pedagogie', {action, ...donnees});
function peutQuitter() { return !modifications.size || confirm('Des réponses ne sont pas enregistrées sur PC1. Quitter cette lecture et abandonner ces modifications ?'); }
async function charger(produire) {
  if (!peutQuitter()) return false;
  const numero = ++generation; message('Chargement depuis PC1…', 'chargement');
  $('lecture').setAttribute('aria-busy', 'true');
  try {
    const vue = await produire(); if (numero !== generation || !jeton) return false;
    modifications.clear(); $('lecture').replaceChildren(vue);
    const onglet = vue.getAttribute('data-navigation');
    for (const n of $('navigation').children) {
      if (n.getAttribute('data-navigation') === onglet) n.setAttribute('aria-current','page');
      else n.removeAttribute('aria-current');
    }
    message(''); return true;
  } catch (e) { if (numero === generation) message(e.message, 'erreur'); return false; }
  finally { if (numero === generation) $('lecture').setAttribute('aria-busy', 'false'); }
}
function section(titre, parent) { const s = element('section', undefined, parent); if (titre) element('h3', titre, s); return s; }
function listeVide(liste, parent) { if (!liste.length) element('p', 'Aucun élément disponible pour le moment.', parent).className = 'vide'; }
async function ouvrirSession(session) {
  if (!roles[session.role] || !session.jeton) throw new Error('Réponse de connexion invalide.');
  if (roleAttendu && roleAttendu !== session.role) {
    await fetch('/api/auth/deconnexion', {method: 'POST', headers: {Authorization: `Bearer ${session.jeton}`}, credentials: 'omit', signal:AbortSignal.timeout(10000)}).catch(() => {});
    throw new Error(`Ce QR correspond au rôle ${roles[roleAttendu]}. Utilisez le compte correspondant.`);
  }
  jeton = session.jeton; compte = session; challenge = null;
  $('connexion').hidden = true; $('espace').hidden = false;
  $('bienvenue').textContent = `${compte.nom} · ${roles[compte.role]}`;
  $('avatar').textContent = compte.nom.split(/\s+/).filter(Boolean).slice(0,2).map(n=>n[0]).join('').toUpperCase();
  const nav = $('navigation'); nav.replaceChildren();
  const accueil = navigation(nav, 'Accueil', 'accueil', tableauDeBord);
  if (compte.role === 'APPRENANT') {
    navigation(nav, 'Parcours', 'parcours', () => parcours('java'));
    navigation(nav, 'Mes copies', 'copies', () => copies(1));
    navigation(nav, 'Mon profil', 'profil', profil);
  } else if (compte.role === 'ENSEIGNANT') {
    navigation(nav, 'Apprenants', 'personnes', apprenants);
    navigation(nav, 'Copies', 'copies', () => copies(1));
    navigation(nav, 'Demandes', 'demandes', demandes);
  } else {
    navigation(nav, 'Comptes', 'personnes', () => comptes(1));
    navigation(nav, 'Catalogue', 'parcours', catalogue);
    navigation(nav, 'Mon profil', 'profil', profil);
  }
  if (await charger(tableauDeBord)) accueil.setAttribute('aria-current','page');
}
async function tableauDeBord() {
  const vue = element('div');
  const heros = section('',vue); heros.className = 'heros';
  const texte = element('div',undefined,heros);
  element('span',`VOTRE ESPACE ${roles[compte.role].toUpperCase()}`,texte).className='surtitre';
  element('h2',`Bonjour, ${compte.nom.split(/\s+/)[0]}.`,texte);
  element('p',compte.role==='APPRENANT' ? 'Un peu de pratique, une nouvelle étape. Retrouvez votre progression et continuez à votre rythme.' : 'Retrouvez une vue d’ensemble de votre activité et les prochaines actions à traiter.',texte);
  icone('progres',heros);
  const stats = element('div',undefined,vue); stats.className='grille-stats';
  if (compte.role === 'APPRENANT') {
    const langues=[['java','Java'],['python','Python'],['cpp','C++']];
    const bilans = await Promise.all(langues.map(([langage])=>pedagogie('bilan-parcours',{langage})));
    const total=bilans.reduce((n,b)=>n+b.total,0),valides=bilans.reduce((n,b)=>n+b.valides,0);
    statistique(stats,valides,'Niveaux validés','progres');
    statistique(stats,total,'Niveaux au programme','parcours');
    statistique(stats,bilans.filter(b=>b.reprise).length,'Parcours commencés','copies');
    const titre=element('div',undefined,vue); titre.className='sous-entete'; element('h2','Mes parcours',titre);element('span','Données PC1',titre).className='pastille';
    const grille=element('div',undefined,vue);grille.className='grille-parcours';
    langues.forEach(([code,nom],i)=>{
      const bilan=bilans[i],s=section('',grille);
      const logo=element('span',code==='java'?'Ja':code==='python'?'Py':'C++',s);logo.className=`langage-logo langage-${code}`;
      element('h3',nom,s);element('p',`${bilan.valides} sur ${bilan.total} niveaux validés`,s);
      const progression=element('progress',undefined,s);progression.max=Math.max(1,bilan.total);progression.value=bilan.valides;
      progression.setAttribute('aria-label',`Progression ${nom} : ${bilan.valides} sur ${bilan.total}`);
      bouton(s,bilan.reprise?'Reprendre mon parcours':'Explorer le parcours',()=>charger(()=>bilan.reprise?contenu(code,bilan.reprise.niveau_id):parcours(code)));
    });
  } else if (compte.role === 'ENSEIGNANT') {
    const [eleves,recues]=await Promise.all([pedagogie('mes-apprenants'),pedagogie('demandes-recues')]);
    statistique(stats,eleves.length,'Apprenants suivis','personnes');
    statistique(stats,eleves.reduce((n,a)=>n+Number(a.a_corriger||0),0),'Copies à corriger','copies');
    statistique(stats,recues.filter(d=>d.statut==='EN_ATTENTE').length,'Demandes en attente','demandes');
    const s=section('Le suivi de votre formation',vue);element('p','Consultez l’activité de vos apprenants, leurs copies et les nouvelles demandes d’accès.',s);
    bouton(s,'Voir mes apprenants',()=>charger(apprenants));bouton(s,'Traiter les demandes',()=>charger(demandes));
  } else {
    const r=await api('/api/admin/comptes?page=1&taille=1');
    statistique(stats,r.total,'Comptes au total','personnes');statistique(stats,r.enAttente,'En attente de décision','demandes');statistique(stats,r.acceptes,'Comptes acceptés','securite');
    const s=section('Administration de la plateforme',vue);element('p','Suivez les inscriptions et consultez les comptes de votre établissement. Chaque décision est vérifiée et enregistrée par PC1.',s);
    bouton(s,'Gérer les inscriptions',()=>charger(()=>comptes(1)));bouton(s,'Consulter le catalogue',()=>charger(catalogue));
  }
  vue.setAttribute('data-navigation', 'Accueil'); return vue;
}
async function profil() {
  const vue=element('div');element('h2','Mon profil',vue);const s=section('Informations du compte connecté',vue);
  const dl=element('dl',undefined,s);
  for(const [libelle,valeur] of [['Nom',compte.nom],['Adresse e-mail',compte.email],['Rôle',roles[compte.role]],['Session valable jusqu’au',new Date(compte.expireLe).toLocaleString('fr-FR')]]){
    const ligne=element('div',undefined,dl);ligne.className='ligne-profil';element('dt',libelle,ligne);element('dd',valeur,ligne);
  }
  const securite=section('Votre session est protégée',vue);element('p','Le téléphone communique en HTTPS avec PC1. Aucun mot de passe ni jeton de session n’est enregistré dans le stockage de ce navigateur.',securite);
  vue.setAttribute('data-navigation', 'Mon profil'); return vue;
}

async function soumission(form, action) {
  const b = form.querySelector('button'); b.disabled = true;
  try { await action(); } catch (e) { message(e.message, 'erreur'); } finally { b.disabled = false; }
}
$('identifiants').addEventListener('submit', e => {
  e.preventDefault(); return soumission(e.currentTarget, async () => {
    message('Vérification auprès de PC1…');
    const essai = generation;
    const secret = $('secret').value; $('secret').value = '';
    const r = await api('/api/auth/connexion', {email: $('email').value.trim(), motDePasse: secret}, 'POST', false);
    if (essai !== generation) { await revoquerTardive(r); return; }
    if (r.identifiant) { challenge = r.identifiant; $('identifiants').hidden = true; $('verification').hidden = false; message(r.message); $('code').focus(); }
    else await ouvrirSession(r);
  });
});
$('verification').addEventListener('submit', e => {
  e.preventDefault(); return soumission(e.currentTarget, async () => {
    const essai = generation;
    const r = await api('/api/auth/code', {identifiant: challenge, code: $('code').value, memoriserAppareil: false}, 'POST', false);
    if (essai !== generation) { await revoquerTardive(r); return; }
    $('code').value = ''; await ouvrirSession(r);
  });
});
async function revoquerTardive(r) {
  if (r.jeton) await fetch('/api/auth/deconnexion', {method:'POST', headers:{Authorization:`Bearer ${r.jeton}`}, credentials:'omit', signal:AbortSignal.timeout(10000)}).catch(() => {});
}
function reinitialiser() {
  ++generation; jeton = null; compte = null; challenge = null; modifications.clear();
  $('lecture').replaceChildren(); $('navigation').replaceChildren(); $('bienvenue').textContent = '';
  $('connexion').hidden = false; $('espace').hidden = true; $('verification').hidden = true;
  $('identifiants').hidden = false; $('code').value = ''; $('secret').value = '';
}
$('annuler').addEventListener('click', () => { reinitialiser(); message('Connexion annulée.'); });
$('sortir').addEventListener('click', async () => {
  if (!peutQuitter()) return;
  const ancien = jeton; reinitialiser();
  try {
    const r = await fetch('/api/auth/deconnexion', {method:'POST', headers:{Authorization:`Bearer ${ancien}`}, credentials:'omit', cache:'no-store', signal:AbortSignal.timeout(10000)});
    if (!r.ok && r.status !== 401) throw new Error('Révocation non confirmée');
    message('Déconnecté.');
  }
  catch { message('Session retirée de ce téléphone. La révocation sur PC1 n’a pas pu être confirmée.'); }
});
async function parcours(langage) {
  const r = await pedagogie('bilan-parcours', {langage}); const vue = element('div');
  const selecteur=element('div',undefined,vue); selecteur.className='selecteur-langue';
  for(const [code,nom] of [['java','Java'],['python','Python'],['cpp','C++']]){const b=bouton(selecteur,nom,()=>charger(()=>parcours(code)));b.setAttribute('aria-pressed',String(code===langage));}
  element('h2', `Parcours ${langage.toUpperCase()} · ${r.valides}/${r.total} niveaux validés`, vue);
  if (r.reprise) bouton(vue, 'Reprendre ma dernière lecture', () => charger(() => contenu(langage, r.reprise.niveau_id)));
  listeVide(r.niveaux || [], vue);
  for (const n of r.niveaux || []) {
    const s = section(`Niveau ${n.rang} · ${n.titre}`, vue); pastille(n.etat,s);
    if (n.etat !== 'VERROUILLE') bouton(s, 'Ouvrir le cours et les exercices', () => charger(() => contenu(langage, n.id)));
  }
  vue.setAttribute('data-navigation', 'Parcours'); return vue;
}
async function contenu(langage, niveau) {
  const r = await pedagogie('contenus', {langage, niveau}); const vue = element('div');
  element('h2', r.niveau.titre, vue);
  for (const b of r.blocs || []) element('pre', b.contenu, section(b.type || 'Cours', vue));
  for (const exercice of r.exercices || []) {
    const s = section('Exercice', vue); element('pre', exercice.enonce, s);
    const champ = element('textarea', undefined, s); champ.setAttribute('aria-label', 'Votre réponse à cet exercice');
    champ.maxLength = 16000; champ.value = exercice.reponse ?? exercice.code_depart ?? '';
    let version = exercice.version, sauvegarde = champ.value;
    champ.addEventListener('input', () => { if (champ.value === sauvegarde) modifications.delete(champ); else modifications.add(champ); });
    const etat = element('p', 'Réponse chargée depuis PC1.', s); etat.setAttribute('role','status');
    bouton(s, 'Enregistrer sur PC1', async () => {
      const texte = champ.value;
      const resultat = await pedagogie('sauver-exercice', {langage, niveau, exercice: exercice.id, version, reponse: texte});
      version = resultat.version; sauvegarde = texte;
      if (champ.value === texte) modifications.delete(champ);
      etat.textContent = 'Enregistré sur PC1. Disponible sur votre poste desktop après actualisation.';
    });
  }
  bouton(vue, 'Mémoriser ce niveau comme point de reprise', async () => {
    await pedagogie('marquer-lecture', {langage, niveau, etape: 'COURS', positionCours: 0, positionExercices: 0});
    message('Point de reprise enregistré sur PC1.');
  });
  element('p','Les évaluations notées et leur soumission restent sur desktop dans cette première version mobile.',vue);
  vue.setAttribute('data-navigation', 'Parcours'); return vue;
}
async function copies(page) {
  const r = await pedagogie('copies-page', {page, taille: 10}); const vue = element('div');
  element('h2', `Copies · Page ${r.page}/${r.pages}`, vue); listeVide(r.copies || [], vue);
  for (const c of r.copies || []) {
    const s = section(`${c.niveau} · ${c.apprenant}`, vue);
    pastille(c.statut,s); element('p', `${c.langage} · Enseignant : ${c.enseignant}`, s);
    element('p', c.publie_le ? `Note publiée : ${c.note ?? '—'} · ${c.commentaire ?? ''}` : 'Décision non publiée.', s);
    // Les réponses restent structurées question par question, jamais injectées comme HTML.
    let sujet, reponses;
    try { sujet = typeof c.sujet === 'string' ? JSON.parse(c.sujet) : c.sujet; reponses = typeof c.reponses === 'string' ? JSON.parse(c.reponses) : c.reponses; } catch { sujet = null; }
    if (Array.isArray(sujet)) sujet.forEach((q, i) => { const d = element('details', undefined, s); element('summary', `Question ${i+1}`, d); element('pre', typeof q === 'string' ? q : q.enonce, d); element('pre', typeof reponses?.[q.id] === 'string' ? reponses[q.id] : JSON.stringify(reponses?.[q.id] ?? 'Réponse indisponible'), d); });
    if (c.code_source) element('pre', c.code_source, s);
  }
  pagination(vue, r, p => copies(p)); vue.setAttribute('data-navigation', compte?.role === 'APPRENANT' ? 'Mes copies' : 'Copies'); return vue;
}
function pagination(vue, r, charge) {
  if (r.page > 1) bouton(vue,'Précédent',() => charger(() => charge(r.page-1)));
  if (r.page < r.pages) bouton(vue,'Suivant',() => charger(() => charge(r.page+1)));
}
async function apprenants() {
  const r = await pedagogie('mes-apprenants'); const vue = element('div'); element('h2','Mes apprenants',vue); listeVide(r,vue);
  for (const a of r) { const s = section(a.nom,vue); element('p',`${a.niveaux_valides} niveaux validés · ${a.a_corriger} copies à corriger`,s); element('p',a.derniere_consultation || 'Aucune lecture récente.',s); }
  vue.setAttribute('data-navigation', 'Apprenants'); return vue;
}
async function demandes() {
  const r = await pedagogie('demandes-recues'); const vue = element('div'); element('h2','Demandes reçues',vue); listeVide(r,vue);
  for (const d of r) {
    const s = section(d.nom || d.apprenant || 'Demande',vue); element('p',`${d.langage} · ${d.statut}`,s);
    if (d.statut === 'EN_ATTENTE') for (const accepter of [true,false]) bouton(s,accepter?'Accepter':'Refuser',async () => {
      if (!confirm(`${accepter?'Accepter':'Refuser'} cette demande ?`)) return;
      await pedagogie('decider-demande',{demande:d.id,accepter}); await charger(demandes);
    });
  } vue.setAttribute('data-navigation', 'Demandes'); return vue;
}
async function comptes(page) {
  const r = await api(`/api/admin/comptes?page=${page}&taille=20`); const vue = element('div');
  element('h2',`Comptes · ${r.total} au total`,vue); listeVide(r.comptes || [],vue);
  for (const c of r.comptes || []) {
    const s = section(c.nom,vue); element('p',`${c.email} · ${roles[c.role] || c.role} · ${c.statutInscription} · ${c.actif?'Actif':'Inactif'}`,s);
    if (c.statutInscription === 'EN_ATTENTE') for (const acceptee of [true,false]) bouton(s,acceptee?'Accepter le compte':'Refuser le compte',async () => {
      if (!confirm(`${acceptee?'Accepter':'Refuser'} le compte de ${c.nom} (${c.email}) ?`)) return;
      const decision = await api('/api/admin/comptes/decision',{email:c.email,acceptee},'PATCH');
      await charger(() => comptes(page)); message(decision.message || 'Décision enregistrée par PC1.');
    });
  }
  pagination(vue,{page:r.page,pages:Math.max(1,Math.ceil(r.total/r.taille))},comptes);vue.setAttribute('data-navigation', 'Comptes'); return vue;
}
async function catalogue() {
  const r = await pedagogie('catalogue-tests'); const vue = element('div'); element('h2','Catalogue pédagogique',vue);listeVide(r,vue);
  for (const n of r) { const s=section(`${n.langage} · Niveau ${n.rang} · ${n.titre}`,vue);element('p',n.statut,s); }
  vue.setAttribute('data-navigation', 'Catalogue'); return vue;
}
window.addEventListener('beforeunload', e => { if(modifications.size){e.preventDefault();e.returnValue='';} });
window.addEventListener('offline', () => message('Connexion perdue. Ne fermez pas cette page si des réponses ne sont pas enregistrées.'));
