package vn.edu.smartcard.student.controller;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import vn.edu.smartcard.student.auth.Pin6;
import vn.edu.smartcard.student.session.SessionManager;
import vn.edu.smartcard.student.viewmodel.Labels;
import java.util.function.Consumer;

public final class TransactionDialogController {
 @FXML private Label transactionTitle,transactionSummary,proofExpiry,transactionError;
 @FXML private PasswordField transactionPin;
 @FXML private Button signTransactionButton,cancelTransactionButton;
 private Consumer<byte[]> submit;private Runnable cancel;
 public void configure(SessionManager.Pending pending,Consumer<byte[]> submit,Runnable cancel){this.submit=submit;this.cancel=cancel;transactionTitle.setText(Labels.purpose(pending.intent().purpose()));transactionSummary.setText(pending.summary());proofExpiry.setText("Challenge hết hạn: "+Labels.date(pending.challenge().expiresAt()));}
 @FXML private void sign(){char[] chars=transactionPin.getText().toCharArray();transactionPin.clear();try{byte[] bytes=Pin6.take(chars);signTransactionButton.setDisable(true);cancelTransactionButton.setDisable(true);submit.accept(bytes);}catch(Exception e){transactionError.setText(e.getMessage());}}
 public void failed(String message){transactionPin.clear();transactionError.setText(message);signTransactionButton.setDisable(false);cancelTransactionButton.setDisable(false);}
 public void clear(){transactionPin.clear();transactionSummary.setText("");}
 @FXML private void cancel(){clear();cancel.run();}
}
