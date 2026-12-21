import canteen.api.SimulationEvent;
import canteen.api.SimulationEventType;
import canteen.api.SimulationSnapshot;
import canteen.domain.OrderRequest;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.*;

/** Eight-window interaction view backed exclusively by the canteen.* business engine. */
public final class LunchDesk extends JPanel {
    private record CustomerChoice(String id,String name,String status) {
        @Override public String toString() { return id+"  "+name+"  ·  "+status; }
    }
    private record DishChoice(String id,String name) {
        @Override public String toString() { return name; }
    }
    private record TicketMenu(String windowId,String dishId,String name,String price) { }

    private final LunchSession session=new LunchSession();
    private final JPanel mainTop=transparent(new BorderLayout(0,6));
    private static final Color NAVY=new Color(0x142d42),TEAL=new Color(0x007665),ORANGE=new Color(0xa74513),PAPER=new Color(0xeff4f5);
    private static final TicketMenu[] TICKETS={
            new TicketMenu("W5","beef-noodles","牛肉面","14.00"),
            new TicketMenu("W6","wonton","馄饨","10.00"),
            new TicketMenu("W7","yellow-chicken","黄焖鸡","16.00"),
            new TicketMenu("W8","claypot","砂锅","18.00")};
    private final JLabel clock=label("",21),tip=label("先让顾客进入食堂，再提交叫号订单或加入现场队伍。",14),calls=label("",15);
    private final JButton[] dishes=new JButton[4],windowButtons=new JButton[8];
    private final JButton play=button("播放 ×10",NAVY),cancel=button("取消待制作",ORANGE),pickup=button("确认取餐",TEAL);
    private final JComboBox<CustomerChoice> customers=new JComboBox<>();
    private final JTextField customerName=new JTextField("顾客",10);
    private final JComboBox<String> queueWindow=new JComboBox<>();
    private final JComboBox<DishChoice> queueDish=new JComboBox<>();
    private final JSpinner quantity=new JSpinner(new SpinnerNumberModel(1,1,20,1));
    private final JButton join=button("加入现场队伍",NAVY),leave=button("退出队伍",ORANGE),buy=button("队首现场购买",TEAL);
    private final javax.swing.Timer timer=new javax.swing.Timer(200,e->{session.advance(2);refresh();});
    private final Map<String,Instant> submittedAt=new HashMap<>();
    private final DefaultTableModel rows=new DefaultTableModel(new String[]{"订单 / 取餐号","顾客","餐品","提交时间","窗口","状态与进度"},0){
        @Override public boolean isCellEditable(int row,int column){return false;}
    };
    private final JTable table=new JTable(rows);
    private final JTextArea eventLog=new JTextArea();
    private long resetSeed=2026L;

    private static JLabel label(String text,int size){JLabel l=new JLabel(text);l.setFont(new Font("Microsoft YaHei",Font.BOLD,size));l.setForeground(NAVY);return l;}
    private static JButton button(String text,Color color){JButton b=new JButton(text);b.setBackground(color);b.setForeground(Color.WHITE);b.setFont(new Font("Microsoft YaHei",Font.BOLD,14));b.setFocusPainted(false);b.setBorder(BorderFactory.createEmptyBorder(6,10,6,10));return b;}
    private static JPanel transparent(LayoutManager layout){JPanel p=new JPanel(layout);p.setOpaque(false);return p;}

    public LunchDesk(){
        super(new BorderLayout(0,8));setBackground(PAPER);setBorder(BorderFactory.createEmptyBorder(12,16,12,16));
        buildHeader();buildMenus();buildWindows();wireEvents();refresh();
    }

    private void buildHeader(){
        JPanel head=transparent(new BorderLayout(10,4));head.add(clock,BorderLayout.WEST);
        JPanel identity=transparent(new FlowLayout(FlowLayout.RIGHT,5,0));identity.add(label("当前顾客",13));customers.setPreferredSize(new Dimension(240,30));identity.add(customers);
        identity.add(customerName);JButton enter=button("进入食堂",TEAL);enter.addActionListener(e->createCustomer());identity.add(enter);head.add(identity,BorderLayout.EAST);
        JPanel top=transparent(new BorderLayout(0,7));top.add(head,BorderLayout.NORTH);
        JPanel actions=transparent(new FlowLayout(FlowLayout.RIGHT,5,0));JButton rush=button("下课 +18 人",TEAL);rush.addActionListener(e->scheduleRush());
        play.addActionListener(e->{if(timer.isRunning())timer.stop();else timer.start();refresh();});
        JButton step=button("+30 秒",NAVY);step.addActionListener(e->{timer.stop();advance(30);});
        JButton reset=button("重置",NAVY);reset.addActionListener(e->reset());
        for(JButton b:List.of(rush,play,step,reset))actions.add(b);actions.add(tip);top.add(actions,BorderLayout.SOUTH);mainTop.add(top,BorderLayout.NORTH);
    }

    private void buildMenus(){
        JPanel menu=transparent(new GridLayout(1,4,8,0));
        for(int i=0;i<TICKETS.length;i++){final int index=i;JButton b=button("",TEAL);dishes[i]=b;b.addActionListener(e->submitTicket(TICKETS[index]));menu.add(b);}
        menu.setPreferredSize(new Dimension(900,58));JPanel wrapper=transparent(new BorderLayout(0,4));wrapper.add(label("点餐叫号窗口 · 可在现场排队期间下单",13),BorderLayout.NORTH);wrapper.add(menu);
        mainTop.add(wrapper,BorderLayout.CENTER);
    }

    private void buildWindows(){
        JPanel wall=transparent(new GridLayout(2,4,8,6));
        for(int i=0;i<windowButtons.length;i++){final String id="W"+(i+1);JButton b=button("",NAVY);windowButtons[i]=b;b.addActionListener(e->toggleWindow(id));wall.add(b);}
        JPanel panel=transparent(new BorderLayout(0,4));panel.add(label("八窗口状态 · 点击卡片暂停 / 恢复接单；已开始的服务继续",13),BorderLayout.NORTH);panel.add(wall,BorderLayout.CENTER);
        panel.setPreferredSize(new Dimension(900,140));
        JPanel center=transparent(new BorderLayout(0,7));center.add(panel,BorderLayout.NORTH);center.add(buildQueueControls(),BorderLayout.SOUTH);
        mainTop.add(center,BorderLayout.SOUTH);add(mainTop,BorderLayout.NORTH);add(buildOrdersAndLog(),BorderLayout.CENTER);
    }

    private JPanel buildQueueControls(){
        JPanel p=transparent(new FlowLayout(FlowLayout.LEFT,7,0));p.add(label("现场排队窗口",13));
        for(String id:List.of("W1","W2","W3","W4"))queueWindow.addItem(id);p.add(queueWindow);
        p.add(queueDish);p.add(new JLabel("数量"));quantity.setPreferredSize(new Dimension(55,28));p.add(quantity);
        join.addActionListener(e->withCustomer(id->session.joinQueue(id,(String)queueWindow.getSelectedItem()),"已加入队尾。"));
        leave.addActionListener(e->withCustomer(id->session.leaveQueue(id),"已退出队伍，原位置已释放。"));
        buy.addActionListener(e->{DishChoice d=(DishChoice)queueDish.getSelectedItem();if(d!=null)withCustomer(id->session.buyAtQueueWindow(id,d.id(),(Integer)quantity.getValue()),"现场服务已开始。" );});
        p.add(join);p.add(leave);p.add(buy);queueWindow.addActionListener(e->updateQueueDishes());return p;
    }

    private JPanel buildOrdersAndLog(){
        table.setFont(new Font("Microsoft YaHei",Font.PLAIN,13));table.setRowHeight(27);table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);table.setSelectionBackground(new Color(0xc5efe6));
        int[] widths={130,130,130,100,100,300};for(int i=0;i<widths.length;i++)table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        table.getSelectionModel().addListSelectionListener(e->updateOrderButtons());
        JPanel ordersPanel=transparent(new BorderLayout(0,4));ordersPanel.add(label("订单状态与制作进度",13),BorderLayout.NORTH);ordersPanel.add(new JScrollPane(table));
        JPanel controls=transparent(new BorderLayout(0,4));calls.setForeground(TEAL);controls.add(calls,BorderLayout.NORTH);
        JPanel orderActions=transparent(new FlowLayout(FlowLayout.RIGHT,6,0));orderActions.add(cancel);orderActions.add(pickup);controls.add(orderActions,BorderLayout.SOUTH);
        cancel.addActionListener(e->cancelSelected());pickup.addActionListener(e->collectSelected());
        JPanel lower=transparent(new BorderLayout(0,4));lower.add(controls,BorderLayout.NORTH);
        JPanel logPanel=transparent(new BorderLayout(0,3));logPanel.add(label("业务事件日志",13),BorderLayout.NORTH);
        eventLog.setEditable(false);eventLog.setRows(6);eventLog.setFont(new Font("Consolas",Font.PLAIN,12));eventLog.setLineWrap(true);logPanel.add(new JScrollPane(eventLog));lower.add(logPanel,BorderLayout.CENTER);
        JSplitPane split=new JSplitPane(JSplitPane.VERTICAL_SPLIT,ordersPanel,lower);split.setResizeWeight(.62);split.setBorder(null);split.setOpaque(false);
        JPanel wrap=transparent(new BorderLayout());wrap.add(split);return wrap;
    }

    private void wireEvents(){
        session.service().addListener(this::recordEvent);
        customers.addActionListener(e->updateOrderButtons());
    }
    private void recordEvent(SimulationEvent event){
        if(event.type()==SimulationEventType.ORDER_SUBMITTED&&event.orderId()!=null)submittedAt.put(event.orderId(),event.time());
        String text=String.format("%s  %-22s 顾客=%s 窗口=%s 订单=%s 工位=%s  %s%n",time(event.time()),event.type(),
                value(event.customerId()),value(event.windowId()),value(event.orderId()),value(event.stationId()),event.description());
        eventLog.append(text);eventLog.setCaretPosition(eventLog.getDocument().getLength());
    }
    private static String value(String value){return value==null?"—":value;}

    private void createCustomer(){try{String name=customerName.getText().isBlank()?"顾客":customerName.getText().trim();String id=session.createCustomer(name);tip.setText("顾客 "+id+" 已进入食堂。");refresh();selectCustomer(id);}catch(RuntimeException ex){showFailure(ex);}}
    private void submitTicket(TicketMenu menu){withCustomer(id->{String order=session.submitTicketOrder(id,menu.windowId(),menu.dishId(),1);tip.setText("已提交叫号订单 "+order+"；取餐号由窗口生成。");},"订单已进入对应窗口队列。");}
    private void toggleWindow(String id){try{session.toggleWindow(id);tip.setText(id+" 状态已切换。");refresh();}catch(RuntimeException ex){showFailure(ex);}}
    private void scheduleRush(){try{session.scheduleRush();tip.setText("已向同一仿真引擎排入 18 位合成客流；可播放或步进观察。");refresh();}catch(RuntimeException ex){showFailure(ex);}}
    void advance(int seconds){try{session.advance(seconds);refresh();}catch(RuntimeException ex){showFailure(ex);}}
    private void reset(){timer.stop();if(JOptionPane.showConfirmDialog(this,"清空本轮顾客、订单与窗口状态？","重置仿真",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        session.reset(++resetSeed);submittedAt.clear();eventLog.setText("");tip.setText("系统已重置。所有状态来自同一个 SimulationEngine。");refresh();}
    private interface CustomerAction { void run(String customerId); }
    private void withCustomer(CustomerAction action,String success){CustomerChoice choice=(CustomerChoice)customers.getSelectedItem();if(choice==null){tip.setText("请先创建顾客并选择身份。");return;}try{action.run(choice.id());if(success!=null)tip.setText(success);refresh();}catch(RuntimeException ex){showFailure(ex);}}
    private void showFailure(RuntimeException ex){tip.setText(ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage());refresh();}

    private void refresh(){
        SimulationSnapshot snapshot=session.snapshot();String selected=selectedCustomerId();
        CustomerChoice[] choices=snapshot.customers().stream().map(c->new CustomerChoice(c.id(),c.name(),c.status().name())).toArray(CustomerChoice[]::new);
        customers.setModel(new DefaultComboBoxModel<>(choices));selectCustomer(selected);
        long queued=snapshot.windows().stream().mapToLong(w->w.customerQueue().size()).sum();long working=snapshot.windows().stream().flatMap(w->w.stations().stream()).filter(s->!s.idle()).count();
        clock.setText("新版食堂业务  /  "+time(snapshot.time())+"    顾客 "+snapshot.customers().size()+"    现场排队 "+queued+"    工位工作中 "+working);
        for(int i=0;i<TICKETS.length;i++){TicketMenu m=TICKETS[i];SimulationSnapshot.WindowView w=findWindow(snapshot,m.windowId());SimulationSnapshot.DishView d=findDish(w,m.dishId());
            int waiting=w.waitingOrders().size();dishes[i].setText("<html><center>"+m.name()+"　¥"+d.unitPrice()+"　"+(d.stock()==0?"售罄":"库存 "+d.stock())+"<br>叫号窗口 "+m.windowId()+"　待制作 "+waiting+"　单份约 "+d.preparationSeconds()+" 秒</center></html>");dishes[i].setEnabled(d.stock()>0&&selectedCustomerId()!=null);}
        for(int i=0;i<windowButtons.length;i++){SimulationSnapshot.WindowView w=findWindow(snapshot,"W"+(i+1));long busy=w.stations().stream().filter(st->!st.idle()).count();String stationText=w.stations().stream().filter(st->!st.idle()).map(st->st.id()+" "+st.orderId()+" "+st.progressPercent()+"%").reduce((a,b)->a+"<br>"+b).orElse("工位空闲");
            windowButtons[i].setBackground(w.status()==canteen.domain.Window.Status.OPEN?NAVY:ORANGE);
            windowButtons[i].setText("<html><center>"+w.id()+"  "+w.name()+"  ·  "+(w.type().equals("QUEUE")?"现场":"叫号")+"  ·  "+w.status()+"<br>现场队列 "+w.customerQueue().size()+"　待制作 "+w.waitingOrders().size()+"　待取 "+w.readyOrders().size()+"　工作工位 "+busy+"<br>"+stationText+"</center></html>");}
        refreshQueueDish(snapshot);refreshOrderRows(snapshot);refreshCalls(snapshot);updateOrderButtons();
        play.setText(timer.isRunning()?"暂停":"播放 ×10");
    }

    private void refreshQueueDish(SimulationSnapshot snapshot){String id=(String)queueWindow.getSelectedItem();if(id==null)return;SimulationSnapshot.WindowView w=findWindow(snapshot,id);DishChoice previous=(DishChoice)queueDish.getSelectedItem();queueDish.removeAllItems();for(var dish:w.menu())queueDish.addItem(new DishChoice(dish.id(),dish.name()));if(previous!=null)for(int i=0;i<queueDish.getItemCount();i++)if(queueDish.getItemAt(i).id().equals(previous.id()))queueDish.setSelectedIndex(i);}
    private void updateQueueDishes(){refreshQueueDish(session.snapshot());}
    private void refreshOrderRows(SimulationSnapshot snapshot){
        rows.setRowCount(snapshot.orders().size());
        for(int i=0;i<snapshot.orders().size();i++){var order=snapshot.orders().get(i);var w=findWindow(snapshot,order.windowId());String number=order.pickupNumber().isBlank()?order.id():order.pickupNumber()+" / "+order.id();
            String status=switch(order.status()){case "WAITING"->"待制作";case "IN_PROGRESS"->progress(w,order);case "READY"->"待取餐";case "COMPLETED"->order.pickupNumber().isBlank()?"现场服务完成":"已取餐";case "CANCELLED"->"已取消";default->order.status();};
            Object[] data={number,customerName(snapshot,order.customerId()),String.join("、",order.items()),submittedAt.containsKey(order.id())?time(submittedAt.get(order.id())):"—",w.id()+" "+w.name(),status};for(int col=0;col<data.length;col++)rows.setValueAt(data[col],i,col);}
    }
    private static String progress(SimulationSnapshot.WindowView w,SimulationSnapshot.OrderView order){return w.stations().stream().filter(s->Objects.equals(s.orderId(),order.id())).findFirst().map(s->"制作中 "+s.progressPercent()+"% · 剩 "+s.remainingSeconds()+" 秒 · "+s.id()).orElse("制作中");}
    private void refreshCalls(SimulationSnapshot snapshot){List<String> ready=new ArrayList<>();for(var w:snapshot.windows())for(String id:w.readyOrders()){var order=snapshot.orders().stream().filter(o->o.id().equals(id)).findFirst().orElse(null);if(order!=null)ready.add(order.pickupNumber()+" → "+w.name()+" ("+order.customerId()+")");}calls.setText("待取餐 "+ready.size()+" 份    "+String.join("　　",ready.stream().limit(5).toList()));}
    private void updateOrderButtons(){SimulationSnapshot snapshot=session.snapshot();int row=table.getSelectedRow();if(row<0){cancel.setEnabled(false);pickup.setEnabled(false);return;}String text=String.valueOf(rows.getValueAt(row,0));int slash=text.indexOf(" / ");String orderId=slash>=0?text.substring(slash+3):text;var order=snapshot.orders().stream().filter(o->o.id().equals(orderId)).findFirst().orElse(null);CustomerChoice c=(CustomerChoice)customers.getSelectedItem();cancel.setEnabled(order!=null&&order.status().equals("WAITING")&&!order.pickupNumber().isBlank()&&c!=null&&c.id().equals(order.customerId()));pickup.setEnabled(order!=null&&order.status().equals("READY")&&c!=null&&c.id().equals(order.customerId()));}
    private void cancelSelected(){var order=selectedOrder();if(order!=null)withCustomer(id->session.cancel(id,order.id()),"叫号订单已取消，库存已恢复。");}
    private void collectSelected(){var order=selectedOrder();if(order!=null)withCustomer(id->session.collect(id,order.id()),"餐品已领取。");}
    private SimulationSnapshot.OrderView selectedOrder(){int row=table.getSelectedRow();if(row<0)return null;String text=String.valueOf(rows.getValueAt(row,0));int slash=text.indexOf(" / ");String id=slash<0?text:text.substring(slash+3);return session.snapshot().orders().stream().filter(o->o.id().equals(id)).findFirst().orElse(null);}
    private String selectedCustomerId(){CustomerChoice choice=(CustomerChoice)customers.getSelectedItem();return choice==null?null:choice.id();}
    private void selectCustomer(String id){if(id==null)return;for(int i=0;i<customers.getItemCount();i++)if(customers.getItemAt(i).id().equals(id)){customers.setSelectedIndex(i);return;}}
    private static SimulationSnapshot.WindowView findWindow(SimulationSnapshot snapshot,String id){return snapshot.windows().stream().filter(w->w.id().equals(id)).findFirst().orElseThrow();}
    private static SimulationSnapshot.DishView findDish(SimulationSnapshot.WindowView w,String id){return w.menu().stream().filter(d->d.id().equals(id)).findFirst().orElseThrow();}
    private static String customerName(SimulationSnapshot snapshot,String id){return snapshot.customers().stream().filter(c->c.id().equals(id)).map(SimulationSnapshot.CustomerView::name).findFirst().orElse(id);}
    private static String time(Instant time){return LocalTime.NOON.plusSeconds(time.getEpochSecond()).format(DateTimeFormatter.ofPattern("HH:mm:ss"));}

    void rush(){scheduleRush();}
    void refreshForTest(){refresh();}
    public static void main(String[] args){
        SwingUtilities.invokeLater(()->{JFrame frame=new JFrame("Canteen of UBAA — Unified Canteen Workbench");LunchDesk desk=new LunchDesk();frame.setContentPane(desk);frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
            frame.addWindowListener(new java.awt.event.WindowAdapter(){@Override public void windowClosing(java.awt.event.WindowEvent e){desk.timer.stop();if(JOptionPane.showConfirmDialog(frame,"本轮仿真状态仅保存在内存中，确认关闭？","结束演示",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION)frame.dispose();}});
            frame.setSize(1180,850);frame.setMinimumSize(new Dimension(1020,720));frame.setLocationRelativeTo(null);frame.setVisible(true);});
    }
}
