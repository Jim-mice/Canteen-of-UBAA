package lunchlab;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

public class LunchLab extends JPanel {
    record Ticket(int id,int arrival,int dish,int seconds) {}
    record Job(Ticket t,int window,int start) {
        int end(){return start+t.seconds();}
        int delay(){return start-t.arrival();}
    }
    interface Rule { int pick(List<Ticket> queue, int window); }
    static Rule rule(int mode, boolean improved){
        if(mode==0 && !improved)
            return (q,w)-> !q.isEmpty() && q.get(0).dish()==w/2 ? 0 : -1;
        return (q,w)->{
            for(int i=0;i<q.size();i++){
                Ticket t=q.get(i);
                if(t.dish()==w/2 && (improved || t.id()%2==w%2))return i;
            }
            return -1;
        };
    }
    static List<Ticket> arrivals(int mode){
        List<Ticket> a=new ArrayList<>();
        for(int i=0;i<60;i++){
            int dish=mode==0 && i<4 ? (i==3?1:0) : (i/2+i/8)%2;
            if(mode==2)dish=i/2%2;
            int duration=mode==2?30:(dish==0?36:18)+(i*17%5)*6;
            if(mode==0 && i<4)duration=i==3?18:60;
            a.add(new Ticket(i,i/6*16+i%6,dish,duration));
        }
        return a;
    }
    static List<Job> simulate(List<Ticket> input, Rule policy,boolean stop){
        int[] free=new int[4];
        List<Ticket> q=new ArrayList<>();
        List<Job> out=new ArrayList<>();
        for(int s=0;out.size()<input.size();s++){
            if(s>5000)throw new IllegalStateException();
            for(Ticket t:input)if(t.arrival()==s)q.add(t);
            boolean used;
            do{
                used=false;
                for(int w=0;w<4;w++){
                    if(free[w]>s || stop && w==0 && s>=60 && s<180)continue;
                    int index=policy.pick(q,w);
                    if(index<0)continue;
                    Job j=new Job(q.remove(index),w,s);
                    free[w]=j.end();out.add(j);used=true;
                }
            }while(used);
        }
        return out;
    }
    int mode=1,sec,last;
    boolean stop;
    List<Job> a,b;
    static final Color ink=new Color(0x122437),muted=new Color(0x526778),red=new Color(0xb94523),green=new Color(0x007361);

    javax.swing.Timer timer=new javax.swing.Timer(80,e->{sec=Math.min(last,sec+2);if(sec==last)((javax.swing.Timer)e.getSource()).stop();repaint();});
    void reset(){
        timer.stop();sec=5;
        List<Ticket> in=arrivals(mode);
        a=simulate(in,rule(mode,false),stop);b=simulate(in,rule(mode,true),stop);
        last=Math.max(end(a),end(b));repaint();
    }
    static int end(List<Job> jobs){return jobs.stream().mapToInt(Job::end).max().orElseThrow();}
    static String stats(List<Job> jobs){
        int[] d=jobs.stream().mapToInt(Job::delay).sorted().toArray();
        return String.format("平均 %.1f 秒     P90 %d 秒     最长 %d 秒",Arrays.stream(d).average().orElseThrow(),d[53],d[59]);
    }
    static void label(Graphics2D g,String s,int x,int y,int size,Color c){
        g.setFont(new Font("Microsoft YaHei",Font.BOLD,size));g.setColor(c);g.drawString(s,x,y);
    }
    String clock(int s){return String.format("%02d:%02d:%02d",12+s/3600,s/60%60,s%60);}
    void panel(Graphics2D g,int x,List<Job> jobs,Color color,String title){
        g.setColor(Color.WHITE);g.fillRoundRect(x,108,550,423,28,28);
        label(g,title,x+22,149,24,color);
        int done=0,waiting=0,oldest=0;
        int[] counts=new int[2];
        for(Job j:jobs){
            if(j.end()<=sec)done++;
            if(j.t.arrival()<=sec && j.start()>sec){
                waiting++;counts[j.t.dish()]++;oldest=Math.max(oldest,sec-j.t.arrival());
            }
        }
        label(g,"已取 "+done+" / 60     排队 "+waiting+" 人     已等最久 "+oldest+" 秒",x+22,187,19,ink);
        for(int w=0;w<4;w++){
            int y=227+w*48;
            label(g,new String[]{"面档 A","面档 B","馄饨 C","馄饨 D"}[w],x+22,y,18,ink);
            Job active=null;
            for(Job j:jobs)if(j.window()==w && j.start()<=sec && j.end()>sec)active=j;
            g.setColor(new Color(0xe6edef));g.fillRoundRect(x+113,y-15,210,14,14,14);
            String status=stop && w==0 && sec>=60 && sec<180?"暂停接单":"空闲";
            if(active!=null){
                g.setColor(color);g.fillRoundRect(x+113,y-15,210*(sec-active.start())/active.t.seconds(),14,14,14);
                status=String.format("#%02d    还需 %d 秒",active.t.id()+1,active.end()-sec);
            }
            label(g,status,x+348,y,18,color);
        }
        for(int k=0;k<2;k++){
            int y=420+34*k;
            label(g,(k==0?"面档":"馄饨")+"  "+counts[k],x+22,y,17,muted);
            g.setColor(color);
            for(int i=0;i<counts[k];i++)g.fillOval(x+114+i*13,y-12,10,10);
        }
        label(g,sec>=end(jobs)?stats(jobs):"每个圆点代表一位等候者   ·   清场后显示等待统计",x+22,503,17,ink);
    }
    public void paintComponent(Graphics gg){
        super.paintComponent(gg);
        Graphics2D g=(Graphics2D)gg.create();
        g.scale(getWidth()/1170.,getHeight()/630.);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0xeff4f5));g.fillRect(0,0,1170,630);
        label(g,"午峰实验室   /   同一批人，两种排法",24,48,31,ink);
        label(g,"合成场景     60 份午餐    ×    4 个窗口     |     "+(stop?"面档 A 在 12:01 至 12:03 暂停接新单，手中订单做完":"所有窗口正常接单"),26,83,17,muted);
        label(g,clock(sec),938,64,40,ink);
        panel(g,24,a,red,mode==0?"A    全局严格先到先做":"A    各窗独立排队 · 同菜轮流分配");
        panel(g,596,b,green,"B    同菜共用一队 · 空窗叫下一号");
        String note=mode==0?"看 #04   /   前三人点面，第四人点馄饨。空着的馄饨档可以先做吗？":mode==1?"观察面档 B   /   如果 A 暂停接单，B 能接走还没开做的面单吗？":"对照检查   /   每份都做 30 秒，成对到达。窗口正常时两种排法应该打平。";
        if(sec==last){
            int diff=a.stream().mapToInt(Job::delay).sum()-b.stream().mapToInt(Job::delay).sum();
            note=String.format("本轮合计   /   B 比 A %s等 %.1f 人·分钟      清场时间   A  %s     B  %s",diff>=0?"少":"多",Math.abs(diff)/60.,clock(end(a)),clock(end(b)));
        }
        label(g,note,26,578,22,ink);
        label(g,"等待 = 开始服务 − 到达     /     出餐即取餐     /     P90 为等待从短到长第 54 人     /     切换场景或停窗设置将重置两边",26,613,16,muted);g.dispose();
    }
    void open(){
        reset();
        JFrame f=new JFrame("午峰实验室  ·  独立教学原型");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        JPanel bar=new JPanel();
        JComboBox<String> options=new JComboBox<>(new String[]{"01  队首阻塞","02  午峰分流","03  等速对照"});
        options.setSelectedIndex(mode);
        options.addActionListener(e->{mode=options.getSelectedIndex();reset();});bar.add(options);
        JCheckBox cb=new JCheckBox("设置 A 窗暂停两分钟");
        cb.addActionListener(e->{stop=cb.isSelected();reset();});bar.add(cb);
        for(String s:new String[]{"播放 / 暂停","前进 30 秒","看结果","重置"}){
            JButton btn=new JButton(s);bar.add(btn);
            btn.addActionListener(e->{
                switch(s){
                    case "播放 / 暂停" -> {if(timer.isRunning())timer.stop();else{if(sec==last)reset();timer.start();}}
                    case "前进 30 秒" -> {timer.stop();sec=Math.min(last,sec+30);}
                    case "看结果" -> {timer.stop();sec=last;}
                    default -> reset();
                }repaint();
            });
        }
        for(Component c:bar.getComponents())c.setFont(new Font("Microsoft YaHei",Font.BOLD,15));
        f.add(bar,BorderLayout.NORTH);f.add(this);f.setSize(1120,680);f.setLocationRelativeTo(null);f.setVisible(true);
    }
    public static void main(String[] args)throws Exception{
        LunchLab lab=new LunchLab();
        if(args.length==0){SwingUtilities.invokeLater(lab::open);return;}
        lab.setSize(1170,630);
        for(int m=0;m<3;m++)for(boolean pause:new boolean[]{false,true}){
            lab.mode=m;lab.stop=pause;lab.reset();
            for(List<Job> list:List.of(lab.a,lab.b)){
                assert list.stream().map(Job::t).distinct().count()==60;
                int[] free=new int[4];
                for(Job j:list){
                    assert j.delay()>=0 && j.start()>=free[j.window()] && j.window()/2==j.t.dish();
                    assert !(pause && j.window()==0 && j.start()>=60 && j.start()<180);
                    free[j.window()]=j.end();
                }
            }
            if(m==2 && !pause)assert lab.a.equals(lab.b);
            System.out.println(m+" "+pause+" "+stats(lab.a)+" / "+stats(lab.b)+" "+end(lab.a)+" "+end(lab.b));
            if(m==1 && pause)for(int s:new int[]{125,lab.last}){
                lab.sec=s;
                BufferedImage img=new BufferedImage(1170,630,BufferedImage.TYPE_INT_RGB);
                lab.paint(img.createGraphics());ImageIO.write(img,"png",new File(s==125?"preview.png":"result.png"));
            }
        }
    }
}
