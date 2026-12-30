import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { NotificationService } from 'src/app/common/components/notifications/notification.service';
import { httpErrorInterceptor } from './http-error.interceptor';

describe('httpErrorInterceptor', () => {

  function failingGet(url: string, status: number): { notifications: string[], errorStatus?: number } {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([httpErrorInterceptor])), provideHttpClientTesting()]
    });
    let errorStatus: number | undefined;
    TestBed.inject(HttpClient).get(url).subscribe({ error: err => errorStatus = err.status });
    TestBed.inject(HttpTestingController).expectOne(url).flush(null, { status, statusText: 'Failed' });
    return { notifications: TestBed.inject(NotificationService).notifications.map(n => n.text), errorStatus };
  }

  it.each([400, 404, 409, 500, 502, 503])('notifies about status %i and passes the error on', status => {
    const { notifications, errorStatus } = failingGet('/api/data/nero', status);
    expect(notifications.length).toBe(1);
    expect(errorStatus).toBe(status);
  });

  it('only passes the error on for other statuses', () => {
    const { notifications, errorStatus } = failingGet('/api/data/nero', 401);
    expect(notifications).toEqual([]);
    expect(errorStatus).toBe(401);
  });

});
