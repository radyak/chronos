import { TestBed } from '@angular/core/testing';
import { NgbModal } from '@ng-bootstrap/ng-bootstrap';
import { AdminConfirmService } from './admin-confirm.service';

describe('AdminConfirmService', () => {

  function confirmWith(result: Promise<any>): Promise<boolean> {
    TestBed.configureTestingModule({
      providers: [{ provide: NgbModal, useValue: { open: () => ({ componentInstance: {}, result }) } }]
    });
    return TestBed.inject(AdminConfirmService).confirm('Title', 'Message');
  }

  it('returns true if the dialog is confirmed', async () => {
    expect(await confirmWith(Promise.resolve('OK'))).toBe(true);
  });

  it('returns false if the dialog is dismissed', async () => {
    expect(await confirmWith(Promise.reject('CANCEL'))).toBe(false);
  });

});
