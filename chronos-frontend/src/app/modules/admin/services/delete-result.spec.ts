import { TestBed } from '@angular/core/testing';
import { firstValueFrom, of, throwError } from 'rxjs';
import { SchemaClient } from '../../public/clients/schema.client';
import { AdminDataClient } from '../clients/admin-data.client';
import { AdminSchemaClient } from '../clients/admin-schema.client';
import { AdminConfirmService } from './admin-confirm.service';
import { AdminDataService } from './admin-data.service';
import { AdminSchemaService } from './admin-schema.service';

describe('Deleting', () => {

  const confirm = vi.fn();
  const remove = vi.fn();

  beforeEach(() => {
    confirm.mockReset();
    remove.mockReset();
    TestBed.configureTestingModule({
      providers: [
        { provide: AdminConfirmService, useValue: { confirm } },
        { provide: AdminDataClient, useValue: { deleteEntry: remove } },
        { provide: AdminSchemaClient, useValue: { deleteType: remove } },
        { provide: SchemaClient, useValue: { getSchema: () => of(undefined) } },
      ]
    });
  });

  describe.each([
    ['an entry', () => TestBed.inject(AdminDataService).delete({ elementId: '1', labels: [], attributes: { key: 'nero' } })],
    ['a type', () => TestBed.inject(AdminSchemaService).deleteType({ key: 'Person' })],
  ])('%s', (_name, deleteElement) => {

    it("returns 'deleted' after confirmation", async () => {
      confirm.mockResolvedValue('OK');
      remove.mockReturnValue(of(null));
      expect(await firstValueFrom(deleteElement())).toBe('deleted');
    });

    it("returns 'cancelled' without calling the backend", async () => {
      confirm.mockRejectedValue('CANCEL');
      expect(await firstValueFrom(deleteElement())).toBe('cancelled');
      expect(remove).not.toHaveBeenCalled();
    });

    it('fails if the backend fails', async () => {
      confirm.mockResolvedValue('OK');
      remove.mockReturnValue(throwError(() => new Error('500')));
      await expect(firstValueFrom(deleteElement())).rejects.toThrow();
    });

  });

});
