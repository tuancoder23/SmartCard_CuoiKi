package vn.edu.smartcard.student.controller;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import vn.edu.smartcard.student.dto.ApiDtos.*;
import vn.edu.smartcard.student.viewmodel.Labels;
import java.time.*;
import java.util.function.Consumer;

public final class BorrowDialogController {
 @FXML private Label equipmentLabel,validationLabel;
 @FXML private TextArea reasonField;
 @FXML private DatePicker borrowDate,returnDate;
 @FXML private Button submitBorrowButton,cancelBorrowButton;
 private Equipment equipment;private Consumer<Intent> submit;private Runnable cancel;
 public void configure(Equipment equipment,Consumer<Intent> submit,Runnable cancel){this.equipment=equipment;this.submit=submit;this.cancel=cancel;equipmentLabel.setText(equipment.equipmentCode()+" · "+equipment.name());borrowDate.setValue(LocalDate.now());returnDate.setValue(LocalDate.now().plusDays(2));}
 @FXML private void submit(){String reason=reasonField.getText().strip();LocalDate from=borrowDate.getValue(),due=returnDate.getValue();if(reason.isBlank()||reason.length()>1000||from==null||due==null||from.isBefore(LocalDate.now())||!due.isAfter(from)){validationLabel.setText("Nhập lý do và chọn ngày trả sau ngày nhận. Backend sẽ kiểm tra hạn mượn tối đa.");return;}
  ZoneId zone=ZoneId.systemDefault();Instant start=from.equals(LocalDate.now())?Instant.now():from.atTime(9,0).atZone(zone).toInstant();Instant end=due.atTime(17,0).atZone(zone).toInstant();submitBorrowButton.setDisable(true);submit.accept(new Intent("BORROW_REQUEST",equipment.id(),null,null,reason,start,end));}
 @FXML private void cancel(){reasonField.clear();cancel.run();}
}
