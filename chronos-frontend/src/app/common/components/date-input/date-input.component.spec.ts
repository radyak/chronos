import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { DateInputComponent } from './date-input.component';

@Component({
  imports: [DateInputComponent, ReactiveFormsModule],
  template: '<chronos-date-input [formControl]="control"></chronos-date-input>'
})
class HostComponent {
  control = new FormControl('0032-04-28');
}

describe('DateInputComponent', () => {

  it('follows the disabled state of its form control', () => {
    const fixture = TestBed.createComponent(HostComponent);
    const element: HTMLElement = fixture.nativeElement;
    const disabledStates = () => {
      fixture.detectChanges();
      return Array.from(element.querySelectorAll('.form-control, input')).map(el => el.matches(':disabled'));
    };

    expect(disabledStates()).toEqual([false, false, false, false]);
    fixture.componentInstance.control.disable();
    expect(disabledStates()).toEqual([true, true, true, true]);
    fixture.componentInstance.control.enable();
    expect(disabledStates()).toEqual([false, false, false, false]);
  });

});
