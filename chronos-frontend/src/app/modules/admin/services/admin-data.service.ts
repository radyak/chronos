import { inject, Injectable } from '@angular/core';
import { catchError, Observable, tap } from 'rxjs';
import { NotificationService } from 'src/app/common/components/notifications/notification.service';
import { EntryDTO } from 'src/app/common/model/data/response/entry.dto';
import { ErrorResponseDTO } from 'src/app/common/model/error-response.dto';
import { AdminDataClient } from '../clients/admin-data.client';

@Injectable({
  providedIn: 'root',
})
export class AdminDataService {

  // Injected Dependencies
  private adminDataClient = inject(AdminDataClient);
  private notificationService = inject(NotificationService);

  public save(entry: EntryDTO): Observable<EntryDTO> {
    const entryKey = entry.attributes['key'];
    return this.adminDataClient.saveEntry(entry).pipe(
      catchError((err: any, caught: Observable<EntryDTO>) => {
        this.notificationService.error(`Error while saving entry "${entryKey}"`);
        throw err as ErrorResponseDTO;
      }),
      tap(() => {
        this.notificationService.success(`Entry "${entryKey}" saved successfully`);
      })
    );
  }

  public delete(entry: EntryDTO): Observable<void> {
    const entryKey = entry.attributes['key'];
    return this.adminDataClient.deleteEntry(entryKey).pipe(
      catchError((err: any) => {
        this.notificationService.error(`Error while deleting entry "${entryKey}"`);
        throw err as ErrorResponseDTO;
      }),
      tap(() => {
        this.notificationService.success(`Entry "${entryKey}" deleted successfully`);
      })
    );
  }

}
