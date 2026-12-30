package vn.edu.smartcard.student.model;
public record CardProfile(String studentCode,String fullName,String dateOfBirth,String gender,String className,String faculty,String email,String phoneNumber){
    @Override public String toString(){return "CardProfile[redacted]";}
}
