import {Component, inject, Input} from '@angular/core';
import {RouterModule} from "@angular/router";
import {NgbModule} from "@ng-bootstrap/ng-bootstrap";
import {CommonModule} from "@angular/common";
import {filter, map, Observable} from "rxjs";
import { AuthService } from 'src/app/general/security/auth.service';
import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { faUser } from '@fortawesome/free-solid-svg-icons';


export interface MenuItem {
  label: string;
  routerLink?: string | string[];
  show$?: Observable<boolean>
}

@Component({
    selector: 'chronos-navbar, [chronos-navbar]',
    templateUrl: './navbar.component.html',
    styleUrls: ['./navbar.component.scss'],
    imports: [
        CommonModule,
        RouterModule,
        NgbModule,
        FontAwesomeModule
    ]
})
export class NavbarComponent {
  isMenuCollapsed = true;
  profileIcon = faUser;

  @Input()
  title?: MenuItem;

  @Input()
  menuItems: Array<MenuItem> = [];

  private readonly authService = inject(AuthService);

  // A field, so that the async pipe keeps one subscription instead of a new one per change detection
  protected readonly userName$: Observable<string> = this.authService.profile$.pipe(
    filter(profile => !!profile),
    map(profile => profile.name)
  );

  isLoggedIn(): boolean {
    return this.authService.isLoggedIn();
  }

  logout(): void {
    this.authService.logout();
  }
}
