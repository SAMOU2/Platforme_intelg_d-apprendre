const $ = id => document.getElementById(id);
const roles = {APPRENANT: 'Apprenant', ENSEIGNANT: 'Enseignant', ADMINISTRATEUR: 'Administrateur'};
const demandeRole = new URL(location.href).searchParams.get('role');
const roleAttendu = Object.hasOwn(roles, demandeRole) ? demandeRole : null;
let jeton = null, compte = null, challenge = null, generation = 0;
const modifications = new Set();
$('role').textContent = roleAttendu ? `Poste ${roles[roleAttendu]} — vos droits seront vérifiés par PC1.` : 'Connectez-vous pour retrouver votre espace.';
function message(texte) { $('etat').textContent = texte; }
function element(tag, texte, parent) {
  const n = document.createElement(tag); if (texte !== undefined) n.textContent = texte;
  if (parent) parent.append(n); return n;
}
function bouton(parent, texte, action) {
  const b = element('button', texte, parent); b.type = 'button';
  b.addEventListener('click', async () => { b.disabled = true; try { await action(); } catch (e) { message(e.message); } finally { b.disabled = false; } });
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
  if (!peutQuitter()) return;
  const numero = ++generation; message('Chargement depuis PC1…');
  try {
    const vue = await produire(); if (numero !== generation || !jeton) return;
    modifications.clear(); $('lecture').replaceChildren(vue); message('Données actualisées depuis PC1.');
  } catch (e) { if (numero === generation) message(e.message); }
}
function section(titre, parent) { const s = element('section', undefined, parent); element('h3', titre, s); return s; }
function listeVide(liste, parent) { if (!liste.length) element('p', 'Aucun élément disponible.', parent); }
async function ouvrirSession(session) {
  if (!roles[session.role] || !session.jeton) throw new Error('Réponse de connexion invalide.');
  if (roleAttendu && roleAttendu !== session.role) {
    await fetch('/api/auth/deconnexion', {method: 'POST', headers: {Authorization: `Bearer ${session.jeton}`}, credentials: 'omit', signal:AbortSignal.timeout(10000)}).catch(() => {});
    throw new Error(`Ce QR correspond au rôle ${roles[roleAttendu]}. Utilisez le compte correspondant.`);
  }
  jeton = session.jeton; compte = session; challenge = null;
  $('connexion').hidden = true; $('espace').hidden = false;
  $('bienvenue').textContent = `${compte.nom} · ${roles[compte.role]}`;
  const nav = $('navigation'); nav.replaceChildren();
  if (compte.role === 'APPRENANT') {
    for (const [code, nom] of [['java','Java'],['python','Python'],['cpp','C++']]) bouton(nav, nom, () => charger(() => parcours(code)));
    bouton(nav, 'Mes copies', () => charger(() => copies(1)));
    await charger(() => parcours('java'));
  } else if (compte.role === 'ENSEIGNANT') {
    bouton(nav, 'Mes apprenants', () => charger(apprenants));
    bouton(nav, 'Copies', () => charger(() => copies(1)));
    bouton(nav, 'Demandes reçues', () => charger(demandes));
    await charger(apprenants);
  } else {
    bouton(nav, 'Comptes', () => charger(() => comptes(1)));
    bouton(nav, 'Catalogue', () => charger(catalogue));
    await charger(() => comptes(1));
  }
}
async function soumission(form, action) {
  const b = form.querySelector('button'); b.disabled = true;
  try { await action(); } catch (e) { message(e.message); } finally { b.disabled = false; }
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
  element('h2', `Parcours ${langage.toUpperCase()} · ${r.valides}/${r.total} niveaux validés`, vue);
  if (r.reprise) bouton(vue, 'Reprendre ma dernière lecture', () => charger(() => contenu(langage, r.reprise.niveau_id)));
  listeVide(r.niveaux || [], vue);
  for (const n of r.niveaux || []) {
    const s = section(`Niveau ${n.rang} · ${n.titre}`, vue); element('p', n.etat, s);
    if (n.etat !== 'VERROUILLE') bouton(s, 'Ouvrir le cours et les exercices', () => charger(() => contenu(langage, n.id)));
  }
  return vue;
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
  return vue;
}
async function copies(page) {
  const r = await pedagogie('copies-page', {page, taille: 10}); const vue = element('div');
  element('h2', `Copies · Page ${r.page}/${r.pages}`, vue); listeVide(r.copies || [], vue);
  for (const c of r.copies || []) {
    const s = section(`${c.niveau} · ${c.apprenant}`, vue);
    element('p', `${c.langage} · ${c.statut} · Enseignant : ${c.enseignant}`, s);
    element('p', c.publie_le ? `Note publiée : ${c.note ?? '—'} · ${c.commentaire ?? ''}` : 'Décision non publiée.', s);
    // Les réponses restent structurées question par question, jamais injectées comme HTML.
    let sujet, reponses;
    try { sujet = typeof c.sujet === 'string' ? JSON.parse(c.sujet) : c.sujet; reponses = typeof c.reponses === 'string' ? JSON.parse(c.reponses) : c.reponses; } catch { sujet = null; }
    if (Array.isArray(sujet)) sujet.forEach((q, i) => { const d = element('details', undefined, s); element('summary', `Question ${i+1}`, d); element('pre', typeof q === 'string' ? q : q.enonce, d); element('pre', typeof reponses?.[q.id] === 'string' ? reponses[q.id] : JSON.stringify(reponses?.[q.id] ?? 'Réponse indisponible'), d); });
    if (c.code_source) element('pre', c.code_source, s);
  }
  pagination(vue, r, p => copies(p)); return vue;
}
function pagination(vue, r, charge) {
  if (r.page > 1) bouton(vue,'Précédent',() => charger(() => charge(r.page-1)));
  if (r.page < r.pages) bouton(vue,'Suivant',() => charger(() => charge(r.page+1)));
}
async function apprenants() {
  const r = await pedagogie('mes-apprenants'); const vue = element('div'); element('h2','Mes apprenants',vue); listeVide(r,vue);
  for (const a of r) { const s = section(a.nom,vue); element('p',`${a.niveaux_valides} niveaux validés · ${a.a_corriger} copies à corriger`,s); element('p',a.derniere_consultation || 'Aucune lecture récente.',s); }
  return vue;
}
async function demandes() {
  const r = await pedagogie('demandes-recues'); const vue = element('div'); element('h2','Demandes reçues',vue); listeVide(r,vue);
  for (const d of r) {
    const s = section(d.nom || d.apprenant || 'Demande',vue); element('p',`${d.langage} · ${d.statut}`,s);
    if (d.statut === 'EN_ATTENTE') for (const accepter of [true,false]) bouton(s,accepter?'Accepter':'Refuser',async () => {
      if (!confirm(`${accepter?'Accepter':'Refuser'} cette demande ?`)) return;
      await pedagogie('decider-demande',{demande:d.id,accepter}); await charger(demandes);
    });
  } return vue;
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
  pagination(vue,{page:r.page,pages:Math.max(1,Math.ceil(r.total/r.taille))},comptes);return vue;
}
async function catalogue() {
  const r = await pedagogie('catalogue-tests'); const vue = element('div'); element('h2','Catalogue pédagogique',vue);listeVide(r,vue);
  for (const n of r) { const s=section(`${n.langage} · Niveau ${n.rang} · ${n.titre}`,vue);element('p',n.statut,s); }
  return vue;
}
window.addEventListener('beforeunload', e => { if(modifications.size){e.preventDefault();e.returnValue='';} });
window.addEventListener('offline', () => message('Connexion perdue. Ne fermez pas cette page si des réponses ne sont pas enregistrées.'));
