package canteen.domain;
import java.util.*;
public final class QueueWindow extends Window { private final Deque<String> queue=new ArrayDeque<>(); public QueueWindow(String id,String name,List<Dish> menu,int stations){super(id,name,menu,stations);} public List<String> queue(){return List.copyOf(queue);} public void join(String id){queue.addLast(id);} public boolean leave(String id){return queue.remove(id);} public String first(){return queue.peekFirst();} public String removeFirst(){return queue.removeFirst();} }
