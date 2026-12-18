package canteen.domain;

import java.util.*;

public abstract class Window {
    public enum Status { OPEN, PAUSED, CLOSED }
    private final String id,name; private final List<ServiceStation> stations; private final Map<String,Dish> menu; private final Map<String,Integer> stock=new LinkedHashMap<>();
    private Status status=Status.OPEN;
    protected Window(String id,String name,List<Dish> dishes,int stationCount){if(id==null||id.isBlank()||name==null||name.isBlank()||stationCount<1)throw new IllegalArgumentException();this.id=id;this.name=name;stations=java.util.stream.IntStream.rangeClosed(1,stationCount).mapToObj(i->new ServiceStation(id+"-S"+i)).toList();Map<String,Dish> m=new LinkedHashMap<>();for(Dish d:dishes){if(m.putIfAbsent(d.id(),d)!=null)throw new IllegalArgumentException("Duplicate dish "+d.id());stock.put(d.id(),d.initialStock());}if(m.isEmpty())throw new IllegalArgumentException("Window menu cannot be empty");menu=Map.copyOf(m);}
    public String id(){return id;} public String name(){return name;} public List<ServiceStation> stations(){return stations;} public Collection<Dish> menu(){return menu.values();} public Status status(){return status;} public void setStatus(Status s){status=Objects.requireNonNull(s);} public int stock(String dish){return stock.getOrDefault(dish,0);} public Dish dish(String id){return menu.get(id);}
    public void takeStock(String id,int count){int n=stock(id);if(count<=0||n<count)throw new IllegalStateException("Insufficient stock: "+id);stock.put(id,n-count);} public void returnStock(String id,int count){stock.computeIfPresent(id,(k,n)->n+count);}
}
