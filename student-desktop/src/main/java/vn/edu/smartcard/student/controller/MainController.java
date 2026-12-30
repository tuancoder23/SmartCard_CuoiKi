package vn.edu.smartcard.student.controller;

import javafx.application.Platform;
import javafx.fxml.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.css.PseudoClass;
import javafx.scene.shape.SVGPath;
import vn.edu.smartcard.student.service.StudentCoordinator;
import vn.edu.smartcard.student.session.SessionManager;
import vn.edu.smartcard.student.smartcard.*;
import vn.edu.smartcard.student.auth.Pin6;
import vn.edu.smartcard.student.dto.ApiDtos.*;
import vn.edu.smartcard.student.model.StudentFailure;
import vn.edu.smartcard.student.viewmodel.*;
import java.io.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Function;

public final class MainController {
 @FXML private VBox sidebar,loginPane,changePane,businessPane,dashboardBox,oldPinBox;
 @FXML private HBox noticeBar;
 @FXML private ScrollPane profilePane;
 @FXML private Label messageLabel,cardStatusLabel,cardIdLabel,triesLabel,changeTitle,pageTitle,pageSubtitle,profileName,profileCode,profileClass,profileCardId,profileDetails,welcomeLabel,homeCardLabel,borrowedCount,pendingCount,approvedCount,overdueCount,violationCount,compensationLabel,eligibilityLabel,pageLabel;
 @FXML private PasswordField loginPin,oldPin,newPin,confirmPin;
 @FXML private ComboBox<String> readerCombo;
 @FXML private ComboBox<Choice> statusCombo,categoryCombo;
 @FXML private TextField searchField;
 @FXML private Button connectButton,loginButton,logoutButton,changePinButton,cancelPinButton,primaryAction,secondaryAction,previousButton,nextButton;
 @FXML private ProgressIndicator busyIndicator;
 @FXML private ImageView profilePhoto,homePhoto;
 @FXML private TableView<DisplayRow> dataTable;
 @FXML private TableColumn<DisplayRow,String> col0,col1,col2,col3,col4,col5;
 private StudentCoordinator coordinator;private SessionManager.Snapshot last;private Workspace previousWorkspace;private CardProtocol.Personal previousPersonal;
 private String section="home";private int page,categoryPage;private long total,pageRevision,categoryRevision;private boolean updating,needsReload,disposed,categoryLoading;private Stage dialog;private Dialog<?> informationDialog;private TransactionDialogController transactionController;
 public record Choice(String code,String label){@Override public String toString(){return label;}}
 @FXML private void initialize(){
  noticeBar.visibleProperty().bind(busyIndicator.visibleProperty().or(messageLabel.textProperty().isNotEmpty()));
  noticeBar.managedProperty().bind(noticeBar.visibleProperty());
  decorateNavigation();
  labelField(loginPane,"Đầu đọc thẻ",readerCombo);labelField(loginPane,"PIN hiện tại",loginPin);
  labelField(oldPinBox,"PIN hiện tại",oldPin);labelField(changePane,"PIN mới",newPin);labelField(changePane,"Xác nhận PIN mới",confirmPin);
  dataTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);pageTitle.setText("Trang chủ");pageSubtitle.setText("Các yêu cầu gần đây và dữ liệu nghiệp vụ từ Backend.");List<TableColumn<DisplayRow,String>> columns=List.of(col0,col1,col2,col3,col4,col5);for(int i=0;i<6;i++){final int column=i;columns.get(i).setCellValueFactory(c->new ReadOnlyStringWrapper(c.getValue().cell(column)));}dataTable.getSelectionModel().selectedItemProperty().addListener((o,old,row)->actions());}
 private void labelField(Parent pane,String text,Control field){for(Node node:pane.lookupAll(".label"))if(node instanceof Label label&&text.equals(label.getText()))label.setLabelFor(field);}
 private void decorateNavigation(){
  Map<String,String> icons=Map.of(
   "home","M3 11 L12 3 L21 11 M5 9 V21 H10 V15 H14 V21 H19 V9",
   "profile","M16 7 A4 4 0 1 1 8 7 A4 4 0 1 1 16 7 M4 21 V19 A8 8 0 0 1 20 19 V21",
   "equipment","M3 4 H21 V16 H3 Z M8 21 H16 M12 16 V21",
   "requests","M6 3 H18 V21 H6 Z M9 8 H15 M9 12 H15 M9 16 H13",
   "borrows","M3 7 L12 3 L21 7 V18 L12 22 L3 18 Z M3 7 L12 11 L21 7 M12 11 V22",
   "returns","M20 7 H4 M8 3 L4 7 L8 11 M4 17 H20 M16 13 L20 17 L16 21",
   "history","M3 11 A9 9 0 1 1 6 19 M3 4 V11 H10 M12 7 V12 L16 14",
   "violations","M12 3 L22 21 H2 Z M12 9 V14 M12 17 V18",
   "pin","M6 10 V7 A6 6 0 0 1 18 7 V10 M4 10 H20 V22 H4 Z M12 14 V18");
  for(Node node:sidebar.getChildren())if(node instanceof Button button){SVGPath icon=new SVGPath();icon.setContent(icons.get(button.getUserData()));icon.getStyleClass().add("nav-icon");icon.setScaleX(.75);icon.setScaleY(.75);icon.setMouseTransparent(true);button.setGraphic(icon);}
 }
 private void updateNavigation(){for(Node node:sidebar.getChildren())if(node instanceof Button button)button.pseudoClassStateChanged(PseudoClass.getPseudoClass("active"),section.equals(button.getUserData()));}
 public void configure(StudentCoordinator coordinator){this.coordinator=coordinator;coordinator.sessions().listen(state->{if(!disposed)Platform.runLater(()->{if(!disposed&&coordinator.sessions().current(state.generation()))render(state);});});coordinator.onReadersChanged(readers->fx(()->{updateReaders(readers);var state=coordinator.sessions().snapshot();if(state.phase()==SessionManager.Phase.WAITING&&!state.busy()&&readers.stream().anyMatch(r->r.name().equals(readerCombo.getValue())&&r.present()))messageLabel.setText("Đã phát hiện thẻ. Bấm Kết nối thẻ rồi nhập PIN để xác thực.");}));refreshReaders();coordinator.start();}
 private void render(SessionManager.Snapshot state){
  boolean changed=last==null||state.generation()!=last.generation();last=state;if(changed){pageRevision++;categoryRevision++;categoryLoading=false;}
  if(changed){clearSecrets();closeDialog();dataTable.getItems().clear();profilePhoto.setImage(null);homePhoto.setImage(null);previousPersonal=null;previousWorkspace=null;profileName.setText("");profileCode.setText("");profileClass.setText("");profileCardId.setText("");profileDetails.setText("");welcomeLabel.setText("");homeCardLabel.setText("");for(Label metric:List.of(borrowedCount,pendingCount,approvedCount,overdueCount,violationCount,compensationLabel,eligibilityLabel))metric.setText("");searchField.clear();section="home";page=0;pageTitle.setText("Trang chủ");pageSubtitle.setText("Các yêu cầu gần đây và dữ liệu nghiệp vụ từ Backend.");}
  boolean authenticated=state.phase()==SessionManager.Phase.AUTHENTICATED;boolean first=state.phase()==SessionManager.Phase.FIRST_CHANGE;
  boolean normalChange=authenticated&&section.equals("pin"),showProfile=authenticated&&section.equals("profile");
  visible(sidebar,authenticated);visible(loginPane,!authenticated&&!first);visible(changePane,first||normalChange);visible(profilePane,showProfile);visible(businessPane,authenticated&&!normalChange&&!showProfile);visible(oldPinBox,!first);visible(dashboardBox,authenticated&&section.equals("home"));
  changeTitle.setText(first?"Đổi PIN lần đầu":"Đổi PIN đang sử dụng");messageLabel.setText(state.message());busyIndicator.setManaged(true);busyIndicator.setVisible(state.busy());
  cardStatusLabel.setText(state.card()==null?"Chưa kết nối thẻ":"Thẻ "+state.card().cardId());cardIdLabel.setText(state.card()==null?"Card ID: chưa đọc":"Card ID: "+state.card().cardId());triesLabel.setText(state.card()==null?"Lượt thử PIN: chưa đọc":"Lượt thử PIN còn lại: "+state.card().status().tries());
  loginButton.setDisable(state.busy()||state.phase()!=SessionManager.Phase.PIN_REQUIRED||(state.card()!=null&&state.card().status().tries()==0));connectButton.setDisable(state.busy());changePinButton.setDisable(state.busy());cancelPinButton.setDisable(state.busy());loginPin.setDisable(state.busy()||state.phase()!=SessionManager.Phase.PIN_REQUIRED);sidebar.setDisable(state.busy());logoutButton.setDisable(state.phase()==SessionManager.Phase.WAITING&&!state.busy());dataTable.setDisable(state.busy());
  searchField.setDisable(state.busy());statusCombo.setDisable(state.busy());categoryCombo.setDisable(state.busy());previousButton.setDisable(state.busy()||page==0);nextButton.setDisable(state.busy()||(page+1)*20>=total);
  if(authenticated&&state.personal()!=null&&state.workspace()!=null){
   var p=state.personal().profile();if(previousPersonal!=state.personal()){
    Image image=new Image(new ByteArrayInputStream(state.personal().photo()),160,170,true,true);if(image.isError()){coordinator.invalidate("INVALID_PROFILE");return;}profilePhoto.setImage(image);homePhoto.setImage(image);previousPersonal=state.personal();
    profileName.setText(p.fullName());profileCode.setText("Mã sinh viên: "+p.studentCode());profileClass.setText("Lớp: "+p.className());profileCardId.setText("Card ID: "+state.card().cardId());profileDetails.setText("Ngày sinh: "+p.dateOfBirth()+"\nGiới tính: "+switch(p.gender()){case "0"->"Nữ";case "1"->"Nam";default->"Khác";}+"\nKhoa: "+p.faculty()+"\nEmail: "+p.email()+"\nĐiện thoại: "+p.phoneNumber());welcomeLabel.setText("Xin chào, "+p.fullName());homeCardLabel.setText(p.studentCode()+" · "+p.className()+" · "+state.card().cardId());
   }
   var d=state.workspace().dashboard();borrowedCount.setText(Long.toString(d.borrowed()));pendingCount.setText(Long.toString(d.pendingRequests()));approvedCount.setText(Long.toString(d.approvedRequests()));overdueCount.setText(Long.toString(d.overdue()));violationCount.setText(Long.toString(d.unpaidViolations()));compensationLabel.setText(Labels.money(d.unpaidCompensation()));eligibilityLabel.setText(d.eligibility().eligible()?"Đang đáp ứng điều kiện mượn; Backend kiểm tra lại theo từng thiết bị.":"Chưa đáp ứng điều kiện mượn. Kiểm tra thiết bị quá hạn, giới hạn mượn và bồi thường chưa thanh toán.");
   if(previousWorkspace!=state.workspace()){previousWorkspace=state.workspace();needsReload=true;}
   if(needsReload&&!state.busy()&&state.pending()==null&&!normalChange&&!showProfile){needsReload=false;loadPage(true);}
  }
  actions();
  updateNavigation();
 }
 private void applyRows(List<DisplayRow> rows){
  var items=dataTable.getItems();if(items.equals(rows))return;
  DisplayRow selected=dataTable.getSelectionModel().getSelectedItem();String selectedId=selected==null?null:selected.id();
  boolean sameOrder=items.size()==rows.size();for(int i=0;sameOrder&&i<rows.size();i++)sameOrder=items.get(i).id().equals(rows.get(i).id());
  if(sameOrder){for(int i=0;i<rows.size();i++)if(!items.get(i).equals(rows.get(i)))items.set(i,rows.get(i));}
  else items.setAll(rows);
  if(selectedId!=null)for(int i=0;i<items.size();i++)if(items.get(i).id().equals(selectedId)){dataTable.getSelectionModel().select(i);break;}
 }
 private static void visible(Node node,boolean value){node.setVisible(value);node.setManaged(value);}
 @FXML private void refreshReaders(){if(coordinator==null)return;coordinator.readers().whenComplete((list,e)->fx(()->{if(e!=null){showError(e);return;}updateReaders(list);}));}
 private void updateReaders(List<CardReaders.Reader> list){String selected=readerCombo.getValue();List<String> names=list.stream().map(CardReaders.Reader::name).toList();if(!readerCombo.getItems().equals(names))readerCombo.getItems().setAll(names);if(selected!=null&&readerCombo.getItems().contains(selected))readerCombo.setValue(selected);else if(!list.isEmpty())readerCombo.getSelectionModel().selectFirst();else messageLabel.setText(new StudentFailure("NO_READER").getMessage());}
 @FXML private void connect(){String reader=readerCombo.getValue();if(reader==null){messageLabel.setText(new StudentFailure("NO_READER").getMessage());return;}clearSecrets();observe(coordinator.connect(reader));}
 @FXML private void login(){char[] value=loginPin.getText().toCharArray();loginPin.clear();try{observe(coordinator.login(Pin6.take(value)));}catch(StudentFailure e){messageLabel.setText(e.getMessage());}}
 @FXML private void submitPinChange(){char[] a=oldPin.getText().toCharArray(),b=newPin.getText().toCharArray(),c=confirmPin.getText().toCharArray();clearSecrets();byte[] old=null,next=null,confirm=null;try{boolean first=last.phase()==SessionManager.Phase.FIRST_CHANGE;if(!first)old=Pin6.take(a);else Arrays.fill(a,'\0');next=Pin6.take(b);confirm=Pin6.take(c);observe(coordinator.changePin(old,next,confirm));}catch(Exception e){Pin6.wipe(old,next,confirm);Arrays.fill(a,'\0');Arrays.fill(b,'\0');Arrays.fill(c,'\0');showError(e);}}
 @FXML private void cancelPinChange(){clearSecrets();if(last.phase()==SessionManager.Phase.FIRST_CHANGE)coordinator.logout();else home();}
 @FXML private void logout(){clearSecrets();closeDialog();coordinator.logout();}
 @FXML private void home(){navigate("home","Trang chủ","Các yêu cầu gần đây và dữ liệu nghiệp vụ từ Backend.");}
 @FXML private void profile(){navigate("profile","Thông tin cá nhân","");}
 @FXML private void equipment(){navigate("equipment","Danh sách thiết bị","Chọn thiết bị khả dụng để tạo yêu cầu; Backend quyết định quyền mượn.");}
 @FXML private void requests(){navigate("requests","Yêu cầu của tôi","Theo dõi trạng thái phê duyệt và bàn giao thiết bị.");}
 @FXML private void borrows(){navigate("borrows","Thiết bị đang mượn","Yêu cầu trả không đồng nghĩa thiết bị đã được tiếp nhận.");}
 @FXML private void returns(){navigate("returns","Trả thiết bị","Theo dõi yêu cầu trả và kết quả tiếp nhận thiết bị.");}
 @FXML private void history(){navigate("history","Lịch sử","Phiếu mượn/trả và vi phạm theo kết quả Backend.");}
 @FXML private void violations(){navigate("violations","Vi phạm và bồi thường","Phí chính thức do Backend ghi nhận. Liên hệ Admin khi cần thanh toán.");}
 @FXML private void changePinView(){navigate("pin","Đổi PIN","");}
 private void navigate(String section,String title,String subtitle){if(last==null||last.phase()!=SessionManager.Phase.AUTHENTICATED)return;clearSecrets();this.section=section;page=0;categoryPage=0;categoryRevision++;categoryLoading=false;updating=true;searchField.clear();statusCombo.getItems().setAll(statuses(section));statusCombo.getSelectionModel().selectFirst();categoryCombo.getItems().setAll(new Choice("","Tất cả danh mục"));categoryCombo.getSelectionModel().selectFirst();updating=false;pageTitle.setText(title);pageSubtitle.setText(subtitle);visible(categoryCombo,section.equals("equipment"));render(coordinator.sessions().snapshot());if(!section.equals("profile")&&!section.equals("pin"))loadPage();}
 private List<Choice> statuses(String section){String[] states=switch(section){case "equipment"->new String[]{"AVAILABLE","RESERVED","BORROWED","MAINTENANCE","LOST"};case "requests","home"->new String[]{"PENDING","APPROVED","REJECTED","FULFILLED","CANCELLED","EXPIRED"};case "violations"->new String[]{"UNPAID","PAID","RESOLVED"};case "returns"->new String[]{"PENDING","COMPLETED"};case "borrows"->new String[]{"BORROWED"};default->new String[]{"BORROWED","RETURNED","LOST"};};List<Choice> result=new ArrayList<>();result.add(new Choice("","Tất cả trạng thái"));for(String value:states)result.add(new Choice(value,Labels.state(value)));return result;}
 @FXML private void reload(){observe(coordinator.refresh());needsReload=true;}
 @FXML private void search(){page=0;loadPage();}
 @FXML private void filter(){if(!updating){if(categoryCombo.getValue()!=null&&categoryCombo.getValue().code().equals("@more")){loadCategories();return;}page=0;loadPage();}}
 private void loadCategories(){if(categoryLoading)return;categoryLoading=true;long g=coordinator.sessions().generation(),revision=++categoryRevision;coordinator.backgroundPage("categories",Map.of("page",categoryPage,"size",100),Category.class).whenComplete((result,e)->fx(()->{if(!coordinator.sessions().current(g)||!section.equals("equipment")||revision!=categoryRevision)return;categoryLoading=false;if(e!=null){showError(e);return;}updating=true;Choice selected=categoryCombo.getValue();categoryCombo.getItems().removeIf(c->c.code().equals("@more"));for(Category c:result.items())if(categoryCombo.getItems().stream().noneMatch(x->x.code().equals(c.id())))categoryCombo.getItems().add(new Choice(c.id(),c.name()));categoryPage++;if(categoryPage*100<result.total())categoryCombo.getItems().add(new Choice("@more","Tải thêm danh mục…"));if(selected!=null&&categoryCombo.getItems().contains(selected))categoryCombo.setValue(selected);else categoryCombo.getSelectionModel().selectFirst();updating=false;}));}
 @FXML private void previous(){if(page>0){page--;loadPage();}}
 @FXML private void next(){if((page+1)*20<total){page++;loadPage();}}
 private void loadPage(){loadPage(false);}
 private void loadPage(boolean background){if(disposed||last==null||last.phase()!=SessionManager.Phase.AUTHENTICATED||section.equals("pin")||section.equals("profile"))return;if(last.busy()){pageRevision++;needsReload=true;return;}
  long g=coordinator.sessions().generation();String requested=section;Map<String,Object> filters=new HashMap<>();filters.put("page",page);filters.put("size",20);filters.put("search",searchField.getText().strip());Choice state=statusCombo.getValue();if(state!=null&&!state.code().isBlank())filters.put("status",state.code());if(section.equals("borrows"))filters.put("status","BORROWED");Choice cat=categoryCombo.getValue();if(section.equals("equipment")&&cat!=null&&!cat.code().isBlank())filters.put("categoryId",cat.code());
  switch(section){
   case "equipment" -> load("equipment",filters,EquipmentRow.class,DisplayRow::equipment,new String[]{"Mã thiết bị","Tên thiết bị","Danh mục","Tình trạng","Khả dụng","Mô tả"},g,requested,background);
   case "requests","home" -> load("requests",filters,RequestRow.class,DisplayRow::request,new String[]{"Thiết bị","Trạng thái","Dự kiến nhận","Hạn trả","Hết giữ chỗ","Bằng chứng / ghi chú"},g,requested,background);
   case "borrows","history" -> load(section,filters,BorrowRow.class,DisplayRow::borrow,new String[]{"Thiết bị","Trạng thái","Nhận thực tế","Hạn trả","Trả thực tế","Tình trạng"},g,requested,background);
   case "returns" -> load("returns",filters,ReturnRow.class,DisplayRow::returned,new String[]{"Thiết bị","Trạng thái","Gửi yêu cầu","Hạn trả","Tiếp nhận","Ghi chú"},g,requested,background);
   case "violations" -> load("violations",filters,ViolationRow.class,DisplayRow::violation,new String[]{"Thiết bị","Loại vi phạm","Bồi thường","Thanh toán","Ghi nhận","Mô tả"},g,requested,background);
  }
 }
 private <T>void load(String resource,Map<String,Object> filters,Class<T> type,Function<T,DisplayRow> mapper,String[] headers,long g,String requested,boolean background){long revision=++pageRevision;List<TableColumn<DisplayRow,String>> columns=List.of(col0,col1,col2,col3,col4,col5);for(int i=0;i<6;i++)columns.get(i).setText(headers[i]);(background?coordinator.backgroundPage(resource,filters,type):coordinator.page(resource,filters,type)).whenComplete((result,error)->fx(()->{if(!coordinator.sessions().current(g)||!section.equals(requested)||revision!=pageRevision)return;if(background&&last!=null&&(last.busy()||last.pending()!=null)){needsReload=true;return;}if(error!=null){showError(error);return;}applyRows(result.items().stream().map(mapper).toList());total=result.total();pageLabel.setText("Trang "+(result.page()+1)+" · "+total+" kết quả");previousButton.setDisable(page==0);nextButton.setDisable((page+1)*20>=total);actions();if(requested.equals("equipment")&&categoryPage==0)loadCategories();}));}
 private void actions(){DisplayRow selected=dataTable.getSelectionModel().getSelectedItem();boolean enabled=last!=null&&!last.busy()&&last.phase()==SessionManager.Phase.AUTHENTICATED&&selected!=null;
  String text=switch(section){case "equipment"->"Gửi yêu cầu mượn";case "borrows"->"Gửi yêu cầu trả";default->"Chỉ xem";};primaryAction.setText(text);boolean valid=false,cancellable=false;
  if(enabled){Object row=selected.value();if(row instanceof EquipmentRow e)valid=e.equipment().status().equals("AVAILABLE");if(row instanceof RequestRow r){cancellable=Set.of("PENDING","APPROVED").contains(r.request().status());}if(row instanceof BorrowRow b)valid=section.equals("borrows")&&b.borrow().returnedAt()==null&&(b.returned()==null||!b.returned().status().equals("PENDING"));}
  visible(primaryAction,section.equals("equipment")||section.equals("borrows"));primaryAction.setDisable(!enabled||!valid);secondaryAction.setDisable(!enabled||!cancellable);visible(secondaryAction,section.equals("requests")||section.equals("home"));
 }
 @FXML private void primary(){DisplayRow row=dataTable.getSelectionModel().getSelectedItem();if(row==null)return;Object source=row.value();if(source instanceof EquipmentRow e){long g=coordinator.sessions().generation();coordinator.eligible(e.equipment().id()).whenComplete((eligible,error)->fx(()->{if(!coordinator.sessions().current(g))return;if(error!=null){showError(error);return;}if(!eligible.eligible()){messageLabel.setText("Chưa đáp ứng điều kiện mượn: kiểm tra giới hạn, thiết bị quá hạn hoặc bồi thường.");return;}borrowDialog(e.equipment());}));}
  else if(source instanceof BorrowRow b)prepare(new Intent("RETURN_REQUEST",b.equipment().id(),null,b.borrow().id(),null,null,null),b.equipment().name()+"\nPhiếu mượn: "+b.borrow().id()+"\nHạn trả: "+Labels.date(b.borrow().dueAt())+"\nGửi yêu cầu chưa ghi nhận thiết bị đã trả.");
 }
 private void borrowDialog(Equipment e){try{FXMLLoader loader=new FXMLLoader(getClass().getResource("/fxml/borrow-dialog.fxml"));Parent root=loader.load();Stage stage=dialog(root,"Yêu cầu mượn");BorrowDialogController controller=loader.getController();controller.configure(e,intent->{stage.close();dialog=null;prepare(intent,e.name()+"\nLý do: "+intent.reason()+"\nDự kiến nhận: "+Labels.date(intent.expectedBorrowAt())+"\nHạn trả: "+Labels.date(intent.expectedReturnAt()));},stage::close);stage.show();}catch(IOException ex){messageLabel.setText("Không tải được biểu mẫu yêu cầu mượn.");}}
 private void prepare(Intent intent,String summary){long g=coordinator.sessions().generation();coordinator.prepare(intent,summary).whenComplete((pending,error)->fx(()->{if(!coordinator.sessions().current(g))return;if(error!=null){showError(error);return;}try{FXMLLoader loader=new FXMLLoader(getClass().getResource("/fxml/transaction-dialog.fxml"));Parent root=loader.load();Stage stage=dialog(root,"Xác thực giao dịch");transactionController=loader.getController();transactionController.configure(pending,pin->coordinator.authorize(pin).whenComplete((v,err)->fx(()->{closeDialog();if(coordinator.sessions().current(g)){if(err!=null)showError(err);loadPage();}})),()->{coordinator.cancelPending();closeDialog();});stage.setOnCloseRequest(event->{coordinator.cancelPending();transactionController.clear();});stage.show();}catch(IOException ex){coordinator.cancelPending();messageLabel.setText("Không tải được biểu mẫu xác thực giao dịch.");}}));}
 private Stage dialog(Parent root,String title){closeDialog();Stage stage=new Stage();stage.initOwner(dataTable.getScene().getWindow());stage.initModality(Modality.WINDOW_MODAL);stage.setTitle(title);Scene scene=new Scene(root);scene.getStylesheets().add(getClass().getResource("/css/student.css").toExternalForm());stage.setScene(scene);dialog=stage;return stage;}
 @FXML private void secondary(){DisplayRow row=dataTable.getSelectionModel().getSelectedItem();if(row==null||!(row.value() instanceof RequestRow r))return;Alert confirm=new Alert(Alert.AlertType.CONFIRMATION,"Hủy yêu cầu mượn thiết bị này?",new ButtonType("Hủy yêu cầu",ButtonBar.ButtonData.OK_DONE),new ButtonType("Quay lại",ButtonBar.ButtonData.CANCEL_CLOSE));confirm.setHeaderText("Xác nhận hủy yêu cầu");confirm.initOwner(dataTable.getScene().getWindow());trackDialog(confirm);confirm.showAndWait().filter(b->b.getButtonData()==ButtonBar.ButtonData.OK_DONE).ifPresent(b->coordinator.cancelRequest(r.request().id()).whenComplete((v,e)->fx(()->{if(e!=null)showError(e);loadPage();})));}
 @FXML private void detail(){DisplayRow row=dataTable.getSelectionModel().getSelectedItem();if(row==null)return;StringBuilder text=new StringBuilder("Mã giao dịch / đối tượng: "+row.id()+"\n\n");List<TableColumn<DisplayRow,String>> columns=List.of(col0,col1,col2,col3,col4,col5);for(int i=0;i<6;i++)text.append(columns.get(i).getText()).append(": ").append(row.cell(i)).append('\n');if(row.value() instanceof BorrowRow b)for(Violation v:b.violations())text.append("\nVi phạm: ").append(Labels.state(v.type())).append(" · ").append(Labels.money(v.compensationFee())).append(" · ").append(Labels.state(v.paymentStatus()));Alert info=new Alert(Alert.AlertType.INFORMATION,text.toString(),new ButtonType("Đóng",ButtonBar.ButtonData.OK_DONE));info.setHeaderText("Thông tin từ Backend");info.initOwner(dataTable.getScene().getWindow());trackDialog(info);info.showAndWait();}
 private void observe(CompletableFuture<?> future){long g=coordinator.sessions().generation();future.whenComplete((v,e)->{if(e!=null)fx(()->{if(coordinator.sessions().current(g))showError(e);});});}
 private void showError(Throwable error){while((error instanceof CompletionException||error instanceof ExecutionException)&&error.getCause()!=null)error=error.getCause();if(error instanceof StudentFailure failure){if(!failure.code().equals("BUSY")&&!failure.code().equals("STALE_SESSION"))messageLabel.setText(failure.getMessage());}else messageLabel.setText("Không hoàn tất thao tác. Kiểm tra kết nối rồi tải lại trạng thái.");}
 private void fx(Runnable action){if(!disposed)Platform.runLater(()->{if(!disposed)action.run();});}
 private void clearSecrets(){loginPin.clear();oldPin.clear();newPin.clear();confirmPin.clear();}
 private void trackDialog(Dialog<?> value){value.getDialogPane().getStylesheets().add(getClass().getResource("/css/student.css").toExternalForm());informationDialog=value;value.setOnHidden(event->{if(informationDialog==value)informationDialog=null;});}
 private void closeDialog(){if(informationDialog!=null){Dialog<?> previous=informationDialog;informationDialog=null;previous.close();}if(transactionController!=null){transactionController.clear();transactionController=null;}if(dialog!=null){Stage old=dialog;dialog=null;old.close();}}
 public void dispose(){disposed=true;clearSecrets();closeDialog();dataTable.getItems().clear();profilePhoto.setImage(null);homePhoto.setImage(null);profileDetails.setText("");profileName.setText("");profileCode.setText("");last=null;previousPersonal=null;previousWorkspace=null;}
}
