import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { tap } from 'rxjs';
import { NotificationService } from 'src/app/common/components/notifications/notification.service';

interface ErrorConfig {
  title: string;
  message: string;
}

const ERROR_MAP: ReadonlyMap<number, ErrorConfig> = new Map([
  [400, { title: 'Client error', message: 'Invalid data sent to server' }],
  [404, { title: 'Client error', message: 'Resource not found' }],
  [409, { title: 'Client error', message: 'Data conflicts with existing data' }],
  [500, { title: 'Server error', message: 'Unknown error occurred on server side' }],
  [502, { title: 'Server error', message: 'A remote service failed' }],
  [503, { title: 'Server error', message: 'A remote service is unavailable' }],
]);

/** Notifies the user about failed requests and passes the error on. */
export const httpErrorInterceptor: HttpInterceptorFn = (request, next) => {
  const notificationService = inject(NotificationService);
  return next(request).pipe(
    tap({
      error: (error: HttpErrorResponse) => {
        const errorConfig = ERROR_MAP.get(error.status);
        if (errorConfig) {
          notificationService.error(errorConfig.message, errorConfig.title);
        }
      }
    })
  );
};
