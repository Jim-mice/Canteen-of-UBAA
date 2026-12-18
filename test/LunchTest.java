import static menu.DishType.*;
import static order.OrderStatus.*;
import java.awt.*;
import javax.swing.*;

public class LunchTest {
    static void check(boolean ok){ if(!ok) throw new AssertionError(); }
    public static void run(){
        var s=new LunchSession();
        for(int i=0;i<9;i++)s.take(BEEF_NOODLES);
        String wonton=s.take(WONTON);
        check(s.orders.findById(wonton).orElseThrow().status()==IN_PROGRESS);
        check(s.estimate(BEEF_NOODLES,3)==120);
        s.toggle(s.windows.get(0));
        check(s.estimate(BEEF_NOODLES,3)==180);
        check(!s.cancel("001") && !s.orders.collect("001"));
        s.advance(60);
        check(s.window("005").equals("2 号窗") && s.waiting(BEEF_NOODLES).size()==2);
        check(s.orders.collect("001") && !s.orders.collect("001"));
        s.advance(60);
        check(s.pauseLeft(s.windows.get(0))==0 && s.waiting(BEEF_NOODLES).isEmpty());
        var t=new LunchSession();
        t.toggle(t.windows.get(6));
        for(int i=0;i<5;i++)check(t.take(YELLOW_BRAISED_CHICKEN)!=null);
        check(t.take(YELLOW_BRAISED_CHICKEN)==null && t.estimate(YELLOW_BRAISED_CHICKEN,0)==140);
        check(t.cancel("001") && !t.cancel("001") && t.left(YELLOW_BRAISED_CHICKEN)==1);
        t.take(YELLOW_BRAISED_CHICKEN);
        t.advance(119);
        check(t.waiting(YELLOW_BRAISED_CHICKEN).size()==5);
        t.advance(101);
        check(t.orders.findByStatus(COMPLETED).size()==5);
        t.toggle(t.windows.get(7)); t.take(HUNAN_SPECIALTY); t.toggle(t.windows.get(7));
        check(t.remaining("007")==85);
        System.out.println("PASS LunchTest");
    }
    static void layout(Component c){
        if(c instanceof Container p){p.doLayout();for(Component k:p.getComponents())layout(k);}
    }
    public static void main(String[] args)throws Exception{
        SwingUtilities.invokeAndWait(()->{
            var desk=new LunchDesk();desk.setSize(1100,660);
            desk.rush();
            for(var c:find(desk))if(c.getText().contains("1  牛肉面"))c.doClick();
            desk.advance(60);layout(desk);
            var img=new java.awt.image.BufferedImage(1100,660,1);
            desk.printAll(img.createGraphics());
            try{javax.imageio.ImageIO.write(img,"png",new java.io.File(args[0]));}
            catch(Exception ex){throw new RuntimeException(ex);}
        });
    }
    static java.util.List<JButton> find(Container p){
        var buttons=new java.util.ArrayList<JButton>();
        for(Component c:p.getComponents()){
            if(c instanceof JButton b && b.getText()!=null)buttons.add(b);
            else if(c instanceof Container child)buttons.addAll(find(child));
        }
        return buttons;
    }
}
