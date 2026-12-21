package canteen.pixel;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

public class PixelLunch extends JPanel {
    LunchScene scene=new LunchScene();
    Floor floor=new Floor();
    int sel=4,speed=1,frame,hover=-1;
    boolean play=true;
    double fraction;
    long last=System.nanoTime();
    double scale(){return Math.min(getWidth()/1440.,getHeight()/900.);}
    public PixelLunch(){
        setBackground(new Color(0x102e33));
        MouseAdapter mouse=new MouseAdapter(){
            void point(MouseEvent e,boolean click){
                double z=scale();
                int x=(int)((e.getX()-getWidth()/2)/z+720),y=(int)((e.getY()-getHeight()/2)/z+450);
                hover=-1;
                for(int i=0;i<8;i++){
                    int dx=x-LunchScene.left(i),dy=y-LunchScene.top(i);
                    if(dx>=0&&dx<240&&dy>=0&&dy<166)hover=i;
                }
                boolean hot=hover!=-1;
                if(hot&&click)sel=hover;
                if(y>=14&&y<=64&&x>=702&&x<1413){
                    hot=true;
                    if(click){
                        if(x<974)speed=(x-702)/68;
                        else if(x>=994&&x<1116)play=!play;
                        else if(x>=1129&&x<1261){play=false;for(int j=0;j<10;j++){scene.tick();for(int k=0;k<4;k++)scene.move(.05);}}
                        else if(x>=1274){scene=new LunchScene();fraction=frame=0;sel=4;play=false;}
                    }
                }
                if(y>=741&&y<=795&&x>=1129&&x<=1418){hot=true;if(click)scene.toggle(sel);}
                if(y>=840&&y<=887&&x>=24&&x<=390){
                    hot=true;
                    if(click){
                        if(x<=215){scene.scheduleRush();play=true;}
                        else if(x>=231){scene.arriveAtSelected(sel);scene.update();}
                    }
                }
                setCursor(Cursor.getPredefinedCursor(hot?Cursor.HAND_CURSOR:Cursor.DEFAULT_CURSOR));repaint();
            }
            public void mouseMoved(MouseEvent e){point(e,false);}
            public void mousePressed(MouseEvent e){point(e,true);}
        };
        addMouseListener(mouse);addMouseMotionListener(mouse);
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("SPACE"),"play");
        getActionMap().put("play",new AbstractAction(){public void actionPerformed(ActionEvent e){play=!play;}});
    }
    void updateClock(){
        long now=System.nanoTime();double dt=Math.min(.15,(now-last)*1e-9);last=now;
        if(play){
            int factor=new int[]{1,2,5,10}[speed];
            fraction+=dt*factor;
            while(fraction>=1){scene.tick();fraction--;}
            scene.move(dt*Math.max(1,factor/3.));frame++;repaint();
        }
    }
    protected void paintComponent(Graphics graphics){
        super.paintComponent(graphics);
        var g=(Graphics2D)graphics.create();double z=scale();
        g.translate((getWidth()-1440*z)/2,(getHeight()-900*z)/2);g.scale(z,z);
        floor.draw(g,scene,frame,sel,hover,play,speed);g.dispose();
    }
    static void render(PixelLunch p,String file)throws Exception{
        var im=new BufferedImage(1440,900,BufferedImage.TYPE_INT_RGB);p.setSize(1440,900);
        Graphics2D g=im.createGraphics();p.paint(g);g.dispose();ImageIO.write(im,"png",new File(file));
    }
    public static void main(String[] args)throws Exception{
        if(args.length>0){
            PixelLunch p=new PixelLunch();render(p,"Preview.png");
            if(args[0].equals("clip")){
                p.scene.scheduleRush();p.speed=1;
                for(int f=0;f<108;f++){
                    p.frame=f*3;
                    if(f%5==0)p.scene.tick();
                    p.scene.move(.1);
                    if(f==45){p.sel=0;p.scene.toggle(0);}
                    render(p,String.format("frames/%03d.png",f));
                }
                return;
            }
            p.scene.scheduleRush();p.scene.toggle(0);
            for(int i=0;i<32;i++){p.scene.tick();for(int j=0;j<6;j++)p.scene.move(.04);}
            p.sel=0;render(p,"Rush.png");p.scene.toggle(0);
            for(int i=0;i<2400;i++){p.scene.tick();if(i%200==0)render(p,"Stress.png");}
            if(!p.scene.engine.listenerFailures().isEmpty())throw new AssertionError();
            System.out.println("PASS 2400 seconds");return;
        }
        SwingUtilities.invokeLater(()->{
            JFrame f=new JFrame("食刻  ·  校园食堂午间模拟");PixelLunch p=new PixelLunch();
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);f.setContentPane(p);
            Rectangle b=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            int w=Math.min(1440,Math.min(b.width-24,(int)((b.height-65)*1.6)));
            p.setPreferredSize(new Dimension(w,w*5/8));f.pack();
            f.setLocationRelativeTo(null);f.setVisible(true);p.last=System.nanoTime();
            new Timer(33,e->p.updateClock()).start();
        });
    }
}
