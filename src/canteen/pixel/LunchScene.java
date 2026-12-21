package canteen.pixel;

import canteen.api.SimulationEvent;
import canteen.api.SimulationEventType;
import canteen.api.SimulationSnapshot;
import canteen.application.CanteenService;
import canteen.config.CanteenDefaults;
import canteen.domain.CustomerStrategy;
import canteen.domain.OrderRequest;
import canteen.domain.Window;
import canteen.simulation.SimulationEngine;

import java.time.Duration;
import java.util.*;

/** Pixel presentation adapter. Domain state and time are read from the shared canteen engine. */
final class LunchScene {
    final SimulationEngine engine = new SimulationEngine(CanteenDefaults.windows(), 42);
    final CanteenService service = engine;
    SimulationSnapshot snap = engine.snapshot();
    final Map<String, Visit> guests = new LinkedHashMap<>(); // Rendering positions only; lifecycle comes from snapshots.
    final Map<String, SimulationSnapshot.OrderView> orders = new HashMap<>();
    final ArrayDeque<int[]> samples = new ArrayDeque<>(); // inside count followed by W1..W8 queue lengths
    final List<String> eventLog = new ArrayList<>();
    int time, serial, pending, walk, busy, wait, done;
    String notice = "食堂营业中";
    final List<SimulationSnapshot.OrderView> ready = new ArrayList<>();
    static final int[] sequence = {0,4,1,7,2,5,3,6,0,1,4,7,2,6,3,5,1,4};

    static final class Visit {
        final String id;
        final int n;
        int line=-1, ticket=-1, takeaway=0, collectAt=-1, bought=-1, leave=-1;
        String order, purchase;
        double x=552,y=817;
        boolean moving,hidden;
        Visit(String id,int n){this.id=id;this.n=n;}
    }

    LunchScene() {
        engine.addListener(this::recordEvent);
        update();
    }

    private void recordEvent(SimulationEvent event) {
        String line = event.time().getEpochSecond()+"s  "+event.type()+"  "+event.description();
        eventLog.add(line);
        if(eventLog.size()>200)eventLog.remove(0);
        notice = event.description();
    }

    SimulationSnapshot.WindowView win(int i){return snap.windows().get(i);}
    int index(String id){return id==null?-1:Integer.parseInt(id.substring(1))-1;}
    boolean open(int i){return win(i).status()==Window.Status.OPEN;}
    void toggle(int i){
        service.setWindowStatus(win(i).id(),open(i)?Window.Status.PAUSED:Window.Status.OPEN);
        update();
    }

    /** Schedule a real future customer arrival through the engine. */
    void arrive(){
        int windowIndex=sequence[serial%sequence.length];
        SimulationSnapshot.WindowView w=win(windowIndex);
        String dish=w.menu().get(0).id();
        long second=snap.time().getEpochSecond()+1;
        String name="同学 "+(++serial);
        if(windowIndex<4)engine.scheduleArrival(new CustomerStrategy.Arrival(second,name,w.id(),dish,1,false));
        else engine.scheduleArrival(new CustomerStrategy.Arrival(second,name,w.id(),dish,1,true));
        pending++;
        notice="已安排顾客到达："+name;
    }

    void arriveAtSelected(int windowIndex){
        SimulationSnapshot.WindowView w=win(windowIndex);
        String name="同学 "+(++serial);
        long second=snap.time().getEpochSecond()+1;
        if(windowIndex<4)engine.scheduleArrival(new CustomerStrategy.Arrival(second,name,w.id(),w.menu().get(0).id(),1,false));
        else engine.scheduleArrival(new CustomerStrategy.Arrival(second,name,w.id(),w.menu().get(0).id(),1,true));
        pending++;
        notice="已安排顾客到达："+name;
    }

    void scheduleRush(){
        long first=snap.time().getEpochSecond()+1;
        String[][] tickets={{"W5","beef-noodles"},{"W6","wonton"},{"W7","yellow-chicken"},{"W8","claypot"}};
        String[][] queues={{"W1","flatbread"},{"W2","rice"},{"W3","set-meal"},{"W4","snack"}};
        for(int i=0;i<18;i++){
            String[] ticket=tickets[i%tickets.length],queue=queues[i%queues.length];
            engine.scheduleArrival(new CustomerStrategy.Arrival(first+i,"午峰顾客 "+(serial+i+1),ticket[0],ticket[1],1,true,
                    queue[0],queue[1],1));
        }
        serial+=18;pending+=18;notice="已安排 18 位午峰顾客进入统一仿真";
    }

    void update(){
        snap=engine.snapshot();time=(int)snap.time().getEpochSecond();
        orders.clear();ready.clear();walk=busy=wait=done=0;
        int inside=0;for(var customer:snap.customers()){
            Visit view=guests.computeIfAbsent(customer.id(),id->new Visit(id,guests.size()+1));
            view.line=index(customer.queueWindowId());
            if(view.line<0&&customer.serviceWindowId()!=null&&index(customer.serviceWindowId())<4)view.line=index(customer.serviceWindowId());
            view.ticket=-1;view.order=null;view.purchase=null;view.bought=-1;view.leave=customer.status()==canteen.domain.Customer.Status.LEFT?time: -1;
            if(customer.status()!=canteen.domain.Customer.Status.LEFT)inside++;
            for(String id:customer.orderIds()){
                SimulationSnapshot.OrderView order=snap.orders().stream().filter(o->o.id().equals(id)).findFirst().orElse(null);
                if(order==null)continue;
                orders.put(id,order);
                if(order.status().equals("READY"))ready.add(order);
                if(order.status().equals("COMPLETED")&&index(order.windowId())<4){view.purchase=id;view.takeaway=index(order.windowId());}
                if(!order.status().equals("COMPLETED")&&!order.status().equals("CANCELLED")&&index(order.windowId())>=4){view.ticket=index(order.windowId());view.order=id;}
            }
            if(view.purchase!=null)view.bought=time;
            if(customer.status()==canteen.domain.Customer.Status.LEFT)view.bought=-1;
        }
        for(var w:snap.windows()){
            walk+=w.customerQueue().size();wait+=w.waitingOrders().size();
            for(var station:w.stations())if(!station.idle())busy++;
        }
        int[] sample=new int[9];sample[0]=inside;for(int i=0;i<8;i++)sample[i+1]=snap.windows().get(i).customerQueue().size();
        samples.add(sample);if(samples.size()>121)samples.removeFirst();
    }

    int inside(){return (int)snap.customers().stream().filter(c->c.status()!=canteen.domain.Customer.Status.LEFT).count();}
    void tick(){engine.advance(Duration.ofSeconds(1));update();if(pending>0)pending--;}

    static int left(int w){return new int[]{24,282,24,282,582,840,582,840}[w];}
    static int top(int w){return w%4<2?139:437;}

    /** Interpolates pixel positions toward locations calculated from actual customer/window/order snapshots. */
    void move(double dt){
        int[] waiting=new int[8];int pick=0;
        for(var customer:snap.customers()){
            Visit v=guests.get(customer.id());if(v==null)continue;
            v.hidden=false;int x=552,y=710;
            if(customer.status()==canteen.domain.Customer.Status.LEFT){x=542;y=908;}
            else if(v.line>=0){int i=v.line;var w=win(i);int idx=w.customerQueue().indexOf(v.id);
                if(idx>=0){x=left(i)+28+idx%5*45;y=top(i)+289;v.hidden=idx>=5;}
                else{x=left(i)+121;y=top(i)+229;for(int j=0;j<w.stations().size();j++)if(v.id.equals(w.stations().get(j).customerId())&&w.stations().size()==2)x+=j==0?-52:52;}
            }else if(v.ticket>=0){int i=v.ticket,ix=waiting[i]++;x=left(i)+27+ix%5*46;y=top(i)+235+(ix%2)*11+ix/5*50;v.hidden=ix>=10;}
            else if(v.bought>=0){x=542;y=793;}
            if(y>812&&customer.status()!=canteen.domain.Customer.Status.LEFT)y=811;
            double dx=x-v.x,dy=y-v.y;
            if(Math.abs(dy)>92&&Math.abs(v.x-552)>17){dx=552-v.x;dy=0;}else if(Math.abs(dy)>80)dx=552-v.x;
            double dist=Math.hypot(dx,dy),step=Math.min(dist,dt*420);v.moving=dist>3;
            if(dist>0){v.x+=dx*step/dist;v.y+=dy*step/dist;}
        }
    }
}
