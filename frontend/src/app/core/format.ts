/** Formatage des montants en dinars tunisiens (3 decimales). */
const formatTnd = new Intl.NumberFormat('fr-TN', {
  minimumFractionDigits: 3,
  maximumFractionDigits: 3,
});

export function tnd(montant: number | null | undefined): string {
  return `${formatTnd.format(montant ?? 0)} TND`;
}

/** "2026-11" -> "novembre 2026" */
export function nomMois(mois: string): string {
  const [annee, m] = mois.split('-').map(Number);
  return new Date(annee, m - 1, 1).toLocaleDateString('fr-FR', { month: 'long', year: 'numeric' });
}

/** Mois courant au format AAAA-MM. */
export function moisCourant(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
}

export function decalerMois(mois: string, delta: number): string {
  const [annee, m] = mois.split('-').map(Number);
  const d = new Date(annee, m - 1 + delta, 1);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
}
