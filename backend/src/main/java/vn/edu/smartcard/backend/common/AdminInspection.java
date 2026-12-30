package vn.edu.smartcard.backend.common;

/** Defense in depth for service calls that do not pass through MVC Bean Validation. */
public final class AdminInspection {
    private AdminInspection(){}
    public static void require(Boolean physicallyChecked,String note){
        DomainError.require(Boolean.TRUE.equals(physicallyChecked),"PHYSICAL_INSPECTION_REQUIRED");
        DomainError.require(note!=null && !note.isBlank() && note.length()<=1000,"INSPECTION_NOTE_REQUIRED");
    }
}
