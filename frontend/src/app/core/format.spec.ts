import { decalerMois, nomMois, tnd } from './format';

describe('format', () => {
  it('affiche les montants en TND avec 3 decimales', () => {
    expect(tnd(1250.5)).toMatch(/1\s?250,500 TND/);
    expect(tnd(null)).toBe('0,000 TND');
  });

  it('decale les mois, y compris en changeant d\'annee', () => {
    expect(decalerMois('2026-01', -1)).toBe('2025-12');
    expect(decalerMois('2026-12', 1)).toBe('2027-01');
  });

  it('donne le nom du mois en francais', () => {
    expect(nomMois('2026-11')).toBe('novembre 2026');
  });
});
