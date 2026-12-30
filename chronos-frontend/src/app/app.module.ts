import { inject, NgModule, provideAppInitializer } from '@angular/core';
import {BrowserModule} from '@angular/platform-browser';

import {AppRoutingModule} from './app-routing.module';
import {AppComponent} from './app.component';
import {BrowserAnimationsModule} from "@angular/platform-browser/animations";
import {NavbarComponent} from "./common/components/navbar/navbar.component";
import {FooterComponent} from "./common/components/footer/footer.component";
import {OAuthModule, OAuthService} from "angular-oauth2-oidc";
import { provideHttpClient, withInterceptors, withInterceptorsFromDi } from "@angular/common/http";
import {WebAppConfigService} from "./general/webconfig/web-app-config.service";
import {environment} from "../environments/environment";
import { AuthService } from './general/security/auth.service';
import { AuthServiceMock } from './general/security/auth.service.mock';
import { adminErrorInterceptor } from './modules/admin/interceptors/admin-error.interceptor';
import { NotificationsComponent } from './common/components/notifications/notifications.component';

@NgModule({
    declarations: [AppComponent,],
    bootstrap: [AppComponent],
    imports: [
        BrowserModule,
        BrowserAnimationsModule,
        AppRoutingModule,
        NavbarComponent,
        FooterComponent,
        OAuthModule.forRoot({
            resourceServer: {
                allowedUrls: [
                    '/api/data/admin',
                    '/api/schema/admin',
                    '/api/wiki/admin',
                ],
                sendAccessToken: true
            },
        }),
        NotificationsComponent
    ],
    providers: [
        {
            provide: AuthService,
            useFactory: () => {
                if (environment.authMode === 'mock') {
                    return new AuthServiceMock();
                }
                return new AuthService(inject(OAuthService), inject(WebAppConfigService));
            }
        },
        provideAppInitializer(() => {
        const initializerFn = ((webAppConfigService: WebAppConfigService) => {
                return () => {
                    //Make sure to return a promise!
                    return webAppConfigService.loadAppConfig();
                };
            })(inject(WebAppConfigService));
        return initializerFn();
      }),
        provideHttpClient(
            withInterceptors([adminErrorInterceptor]),
            // Runs the token interceptor of OAuthModule, which is class-based
            withInterceptorsFromDi()
        )
    ]
})
export class AppModule { }
