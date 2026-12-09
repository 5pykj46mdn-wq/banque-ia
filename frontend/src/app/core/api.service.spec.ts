import { HttpErrorResponse } from '@angular/common/http';
import { messageErreur } from './api.service';

describe('messageErreur', () => {
  it('reprend le message renvoye par le back-end', () => {
    const e = new HttpErrorResponse({ status: 503, error: { code: 'IA_CLE_ABSENTE', message: 'IA non configuree' } });
    expect(messageErreur(e)).toBe('IA non configuree');
  });

  it('signale un serveur injoignable', () => {
    expect(messageErreur(new HttpErrorResponse({ status: 0 }))).toContain('injoignable');
  });
});
