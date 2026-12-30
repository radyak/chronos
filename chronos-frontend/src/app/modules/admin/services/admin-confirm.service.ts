import {Injectable} from '@angular/core';
import {NgbModal} from "@ng-bootstrap/ng-bootstrap";
import { AdminConfirmModal } from '../components/admin-confirm-modal/admin-confirm-modal';

@Injectable({
  providedIn: 'root'
})
export class AdminConfirmService {

  constructor(private modal: NgbModal) {
  }

  /**
   * Asks the user to confirm an action.
   *
   * @returns true if confirmed; false if cancelled, i.e. dismissed in any way
   */
  public confirm(title: string, message: string): Promise<boolean> {
    const modalRef = this.modal.open(AdminConfirmModal, { ariaLabelledBy: 'modal-basic-title' })
    modalRef.componentInstance.title = title;
    modalRef.componentInstance.message = message;
    return modalRef.result.then(() => true, () => false);
  }

}
