import menu.*;
import order.*;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.time.LocalTime;
import java.util.stream.Collectors;

public final class LunchDesk extends JPanel {
    private LunchSession s = new LunchSession();
    private static final Color NAVY=new Color(0x142d42), TEAL=new Color(0x007665),
            ORANGE=new Color(0xa74513), PAPER=new Color(0xeff4f5);
    private final JLabel clock=label("",22), calls=label("",18), tip=label("点击菜品取号，点击窗口模拟补料。选中下方餐票可取消排队或确认取餐。",15);
    private final JButton[] dishes=new JButton[4], counters=new JButton[8];
    private final JButton play=button("播放 ×10",NAVY);
    private final JButton cancel=button("取消排队",ORANGE), pickup=button("确认取餐",TEAL);
    private final Timer timer=new Timer(200,e->advance(2));
    private final DefaultTableModel rows=new DefaultTableModel(new String[]{"餐票","菜品","取号时间","窗口","进度与预计出餐"},0){
        public boolean isCellEditable(int r,int c){return false;}
    };
    private final JTable table=new JTable(rows);
    private static JLabel label(String text,int size){
        var l=new JLabel(text);
        l.setFont(new Font("Microsoft YaHei",Font.BOLD,size)); l.setForeground(NAVY); return l;
    }
    private static JButton button(String text,Color c){
        var b=new JButton(text); b.setBackground(c); b.setForeground(Color.WHITE);
        b.setFont(new Font("Microsoft YaHei",Font.BOLD,16));
        b.setFocusPainted(false); b.setBorder(BorderFactory.createEmptyBorder(7,12,7,12));
        return b;
    }
    private static JPanel line(LayoutManager layout){
        var p=new JPanel(layout); p.setOpaque(false); return p;
    }
    public LunchDesk(){
        super(new BorderLayout(0,10));
        setBackground(PAPER);setBorder(BorderFactory.createEmptyBorder(14,20,14,20));
        var top=line(new BorderLayout(0,9));
        var head=line(new BorderLayout());
        head.add(clock);
        var actions=line(new FlowLayout(FlowLayout.RIGHT,6,0));
        var rush=button("下课 +18 人",TEAL);
        rush.addActionListener(e->rush());
        play.addActionListener(e->{if(timer.isRunning())timer.stop();else timer.start();refresh();});
        var step=button("+30 秒",NAVY);
        step.addActionListener(e->{timer.stop();advance(30);});
        var reset=button("重置",NAVY);
        reset.addActionListener(e->{
            timer.stop();
            if(JOptionPane.showConfirmDialog(this,"清空本轮餐票，回到中午 12 点？","新一轮午餐",JOptionPane.YES_NO_OPTION)==0){
                s=new LunchSession();tip.setText("已重置。点击下课或手动取号。");
            }
            refresh();
        });
        for(var b:new JButton[]{rush,play,step,reset})actions.add(b);
        head.add(actions,BorderLayout.EAST); top.add(head,BorderLayout.NORTH);
        var menus=line(new GridLayout(1,4,9,0));
        for(var d:DishType.values()){
            var b=button("",TEAL); dishes[d.ordinal()]=b; menus.add(b);
            b.addActionListener(e->{
                String id=s.take(d);
                tip.setText(id==null?"已售罄":"已取号  "+id+"    "+LunchMenu.of(d).name()+"    请关注叫号栏");
                refresh(); selectLast();
            });
        }
        menus.setPreferredSize(new Dimension(960,76)); top.add(menus);
        var grid=line(new GridLayout(2,4,9,7));
        for(int i=0;i<counters.length;i++){
            int index=i;
            var b=button("",NAVY); counters[i]=b; grid.add(b);
            b.addActionListener(e->{
                var w=s.windows.get(index);s.toggle(w);
                tip.setText((index+1)+" 号窗"+(s.pauseLeft(w)>0?"补料 120 秒，当前餐继续做。同菜新单由其他开放窗口承接。":"已恢复接单。"));
                refresh();
            });
        }
        var floor=line(new BorderLayout(0,5));
        floor.add(label("档口值班    /    点击暂停接单 2 分钟，再点提前恢复    ·    同菜按取号顺序分配",15),BorderLayout.NORTH);
        grid.setPreferredSize(new Dimension(960,140));floor.add(grid);
        calls.setForeground(TEAL);floor.add(calls,BorderLayout.SOUTH); top.add(floor,BorderLayout.SOUTH);
        add(top,BorderLayout.NORTH);
        table.setFont(new Font("Microsoft YaHei",Font.PLAIN,16));
        table.setRowHeight(32);table.setForeground(NAVY);table.setGridColor(PAPER);
        table.setSelectionBackground(new Color(0xc5efe6));table.setSelectionForeground(NAVY);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setFont(new Font("Microsoft YaHei",Font.BOLD,15));
        var centered=new DefaultTableCellRenderer(); centered.setHorizontalAlignment(SwingConstants.CENTER);
        for(int i=0;i<5;i++){
            var col=table.getColumnModel().getColumn(i);col.setCellRenderer(centered);
            col.setPreferredWidth(new int[]{90,140,160,140,350}[i]);
        }
        table.getSelectionModel().addListSelectionListener(e->buttons());
        add(new JScrollPane(table));
        var bottom=line(new BorderLayout());bottom.add(tip);
        var right=line(new FlowLayout(FlowLayout.RIGHT,7,0));right.add(cancel);right.add(pickup);
        bottom.add(right,BorderLayout.EAST);add(bottom,BorderLayout.SOUTH);
        cancel.addActionListener(e->{if(s.cancel(selected()))tip.setText(selected()+" 已取消，库存已退回。");refresh();});
        pickup.addActionListener(e->{if(s.orders.collect(selected()))tip.setText(selected()+" 已取餐。");refresh();});
        refresh();
    }
    private void selectLast(){
        int r=rows.getRowCount()-1;
        if(r>=0){table.setRowSelectionInterval(r,r);table.scrollRectToVisible(table.getCellRect(r,0,true));}
    }
    private String selected(){return table.getSelectedRow()<0?"":(String)rows.getValueAt(table.getSelectedRow(),0);}
    private void buttons(){
        var o=s.orders.findById(selected()).orElse(null);
        cancel.setEnabled(o!=null && o.status()==OrderStatus.WAITING);
        pickup.setEnabled(o!=null && o.status()==OrderStatus.COMPLETED && !s.orders.picked(o.id()));
    }
    void rush(){
        int n=0;
        for(int i=0;i<18;i++)if(s.take(DishType.values()[i<9?0:i<13?1:i<16?2:3])!=null)n++;
        tip.setText("下课客流    成功 "+n+" 单，售罄未接 "+(18-n)+" 单。选中餐票可查看进度。");
        refresh();
    }
    void advance(int seconds){s.advance(seconds);refresh();}
    private static String time(long t){return LocalTime.NOON.plusSeconds(t).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));}
    void refresh(){
        int count=s.orders.findByStatus(OrderStatus.WAITING).size();
        clock.setText("午峰调度   /   "+time(s.now())+"    排队 "+count+" 人");
        play.setText(timer.isRunning()?"暂停":"播放 ×10");
        for(var d:DishType.values()){
            var b=dishes[d.ordinal()];var menu=LunchMenu.of(d);int left=s.left(d);
            b.setText("<html><center>"+menu.name()+"　¥"+menu.price()+"　"+(left==0?"售罄":"余 "+left+" 份")+
                    "<br>"+(left==0?"暂不可取号":"取号 · 约 "+s.estimate(d,s.waiting(d).size())+" 秒出餐")+"</center></html>");
            b.setEnabled(left>0);
        }
        for(int i=0;i<8;i++){
            var w=s.windows.get(i);String id=s.counters.serving(w);long pause=s.pauseLeft(w);
            var b=counters[i];b.setBackground(pause>0?ORANGE:NAVY);
            b.setText("<html><center>"+(i+1)+"  "+LunchMenu.of(w.dishType()).name()+
                (pause>0?" · 补料 "+pause+"s":"")+"<br>"+(id==null?(pause>0?"暂停接单":"可接单"):"#"+id+"　剩 "+s.remaining(id)+" 秒")+"</center></html>");
        }
        var ready=s.orders.findByStatus(OrderStatus.COMPLETED).stream().filter(o->!s.orders.picked(o.id())).toList();
        calls.setText("待取 "+ready.size()+" 份    "+ready.stream().limit(5).map(o->o.id()+" → "+s.window(o.id())).collect(Collectors.joining("     "))+
                (ready.size()>5?"   … 详见下表":""));
        var all=s.orders.all();
        if(rows.getRowCount()!=all.size())rows.setRowCount(all.size());
        for(int r=0;r<all.size();r++){
            var o=all.get(r);
            Object[] values={o.id(),LunchMenu.of(o.dishType()).name(),time(o.createdAt().getEpochSecond()),s.window(o.id()),s.status(o)};
            for(int c=0;c<5;c++)if(!values[c].equals(rows.getValueAt(r,c)))rows.setValueAt(values[c],r,c);
        }
        buttons();
    }
    public static void main(String[] args){
        SwingUtilities.invokeLater(()->{
            var f=new JFrame("午峰调度  |  校园食堂 · 模拟数据");
            var desk=new LunchDesk();f.setContentPane(desk);
            f.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
            f.addWindowListener(new java.awt.event.WindowAdapter(){
                public void windowClosing(java.awt.event.WindowEvent e){
                    desk.timer.stop();desk.refresh();
                    if(JOptionPane.showConfirmDialog(f,"本轮模拟记录不会保存，确认关闭？","结束午餐",JOptionPane.YES_NO_OPTION)==0)f.dispose();
                }
            });
            f.setSize(1130,700);f.setMinimumSize(new Dimension(970,600));f.setLocationRelativeTo(null);f.setVisible(true);
        });
    }
}
