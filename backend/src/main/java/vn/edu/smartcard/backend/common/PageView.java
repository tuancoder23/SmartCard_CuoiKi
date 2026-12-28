package vn.edu.smartcard.backend.common;
import java.util.List;
public record PageView<T>(List<T> items,int page,int size,long total){
    public PageView {items=List.copyOf(items);page=Math.min(1000000,Math.max(0,page));size=Math.min(100,Math.max(1,size));}
}
