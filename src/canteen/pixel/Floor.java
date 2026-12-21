package canteen.pixel;

import java.awt.*;
import java.util.*;
import static canteen.pixel.LunchScene.*;

final class Floor extends PixelArt {
    static final int[] accents={0xcb5743,0x368775,0xdc8845,0xa75068,0x347c93,0x756197,0xbf5140,0x488365};
    static final int[] light={0xf58456,0x64b593,0xffb751,0xd18489,0x5aaac1,0x9a84b8,0xe07653,0x7aad63};
    final HashMap<Integer,Font> fonts=new HashMap<>();
    LunchScene s;
    int frame,sel,hover;
    void text(String a,int x,int y,int size,int color,boolean mid){
        g.setFont(fonts.computeIfAbsent(size,k->new Font("Microsoft YaHei",Font.BOLD,k)));
        g.setColor(c(color));g.drawString(a,mid?x-g.getFontMetrics().stringWidth(a)/2:x,y);
    }
    void t(String a,int x,int y,int z,int n){text(a,x,y,z,n,false);}
    void m(String a,int x,int y,int z,int n){text(a,x,y,z,n,true);}
    void draw(Graphics2D graphics,LunchScene state,int frame,int selected,int hover,boolean play,int speed){
        g=graphics;s=state;this.frame=frame;sel=selected;this.hover=hover;
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        r(0,0,1440,900,0x153435);
        for(int j=0;j<17;j++)for(int i=0;i<24;i++){
            int x=i*46,y=80+j*46;
            r(x,y,46,46,0xe2ba8c);r(x+1,y+1,44,44,0xffe8bb);
            r(x+2,y+3,43,42,(i+j)%2==0?0xf3d6a9:0xf6dcb2);
            if((i*9+j*7)%13==0){r(x+8,y+9,4,3,0xe6c599);r(x+14,y+7,2,2,0xe6c599);}
        }
        for(int x:new int[]{0,1092}){r(x,80,12,750,WOOD);r(x+3,80,5,750,0xc77e49);}
        for(int i=0;i<2;i++){
            int x=i*552;
            r(x,80,552,47,0x814730);r(x+4,82,544,38,0xba7244);
            for(int k=0;k<13;k++)r(x+20+k*42,82,3,38,0x945334);
            box(x+134,84,284,42,i==0?0x804034:PINE,INK);
            m(i==0?"A   QUEUE WINDOWS":"B   TICKET WINDOWS",x+276,113,21,CREAM);
            for(int k:new int[]{16,424})plantbox(x+k,101,112);
        }
        for(int y:new int[]{179,477}){
            tree(550,y+50,4);
            for(int j=0;j<3;j++){r(548,y+84+j*7,8,4,0xd7ad7f);r(544-j*3,y+85+j*3,16+j*6,3,0xd7ad7f);}
        }
        for(int i=0;i<8;i++)stall(i);
        for(int i:new int[]{0,1,2,3}){
            int x=left(i), y=top(i);
            if(s.win(i).customerQueue().size()>5){box(x+183,y+190,52,29,CREAM,WOOD);m("+"+(s.win(i).customerQueue().size()-5),x+209,y+212,16,WOOD);}
            for(int j=0;j<5;j++){int u=x+28+45*j;r(u-7,y+282,5,7,0xcba374);r(u+2,y+283,5,7,0xcba374);}
        }
        bottom();
        s.guests.values().stream().sorted(Comparator.comparingDouble(a->a.y)).forEach(v->{
            if(v.hidden)return;
            int x=(int)v.x,y=(int)v.y;
            person(x,y,v.n,v.moving?1+frame/5%2:0,false,false);
            if(v.bought>=0)food(x,y-12,v.ticket>=0?v.ticket:Math.max(0,v.takeaway),2);
            if(v.order!=null && s.orders.get(v.order).status().equals("READY")){
                box(x+9,y-73,23,24,GOLD,INK);m("!",x+20,y-54,17,INK);
            }
        });
        panel(play);
        r(0,0,1440,80,PINE);r(0,75,1440,5,0x102e33);
        food(46,43,4,4);t("CANTEEN",91,51,33,CREAM);r(177,23,2,34,0x58746a);t("UBAA CAMPUS",197,49,22,CREAM);t("UNIFIED SIMULATION",313,48,17,MINT);

        int sec=s.time;
        m(String.format("%02d:%02d:%02d",(12+sec/3600)%24,sec/60%60,sec%60),545,52,34,GOLD);
        for(int i=0;i<4;i++)btn(702+68*i,17,62,42,new int[]{1,2,5,10}[i]+"x",speed==i?MINT:0x315655,speed==i?PINE:CREAM);
        btn(994,14,122,48,play?"PAUSE":"RESUME",CREAM,PINE);
        btn(1129,14,132,48,"+10 SEC",0x315655,CREAM);btn(1274,14,139,48,"RESET",0x315655,CREAM);
        r(0,827,1440,73,PINE);r(0,827,1440,4,0x102e33);
        btn(24,840,191,47,"RUSH +18",GOLD,INK);
        btn(231,840,159,47,"+1 CUSTOMER",0x345d59,CREAM);
        t("SELECT A WINDOW",419,871,18,CREAM);
        t(s.pending>0?"ARRIVALS: "+s.pending:s.notice,639,871,18,MINT);
        t("SPACE: PLAY / PAUSE",1160,871,17,CREAM);
    }
    void btn(int x,int y,int w,int h,String str,int col,int fg){
        box(x,y,w,h,col,0x112f30);m(str,x+w/2,y+h/2+7,18,fg);
    }
    void bottom(){
        plantbox(22,781,139);plantbox(350,781,128);
        box(176,757,158,51,0xc1724a,WOOD);r(181,762,148,4,0xf9c884);m("CUSTOMER AREA",255,789,18,CREAM);
        box(498,780,104,44,0x598979,WOOD);m("EXIT",550,808,18,CREAM);
        r(628,791,440,32,WOOD);r(632,795,432,25,0xc37f47);
        for(int i=0;i<17;i++)r(637+i*25,795,3,25,0x9e5636);
        box(620,776,457,22,0xffdeb1,WOOD);box(632,782,133,34,PINE,INK);m("PICKUP",698,806,18,GOLD);
        for(int i=0;i<Math.min(6,s.ready.size());i++)food(793+i*44,781,s.index(s.ready.get(i).windowId()),3);
        tree(1080,816,3);
    }
    void stall(int i){
        int x=left(i),y=top(i),a=accents[i],b=light[i],w=240;
        var win=s.win(i);var d=win.menu().get(0);int n=win.stations().size();
        if(!s.open(i)){a=0x70636a;b=0x998983;}
        if(sel==i||hover==i)box(x-6,y-6,252,178,0xffe284,sel==i?0x963c29:0xffe284);
        r(x+5,y+9,w,165,0xc99b75);
        box(x,y,w,166,0x94543a,INK);r(x+7,y+40,226,76,0xd09a66);
        for(int k=0;k<9;k++){
            r(x+8+k*25,y+49,23,52,0xf7d6a0);
            r(x+8+k*25,y+72,23,2,0xe0bb86);
        }
        r(x+7,y+78,226,7,WOOD);
        for(int k=0;k<3;k++){
            int xx=x+14+k*14,yy=y+64-k%2*5;
            r(xx+3,yy-6,5,6,WOOD);box(xx,yy,12,80+y-yy,k==0?0xd74731:k==1?0xfbb739:0x5c945d,WOOD);
        }
        for(int k=0;k<n;k++){
            int u=x+(n==1?120:75+90*k);
            var st=win.stations().get(k);
            person(u,y+118+(st.idle()?0:frame/10%2*2),i+k,0,true,false);
            if(!st.idle()){
                for(int j=0;j<3;j++){
                    int t=(frame/2+j*9)%24;
                    r(u+20+j*6+(t/4%2)*2,y+97-t,4,7,0xfff4dd);
                }
            }
        }
        r(x+1,y+102,238,9,WOOD);r(x+3,y+103,234,5,0xffdfa1);
        r(x+4,y+112,232,50,0xf2bd76);
        for(int j=0;j<15;j++)r(x+8+j*16,y+112,2,50,0xdfa15e);
        for(int k=0;k<3;k++)if(n==2||k!=1)food(x+33+k*85,y+99,i,3);
        if(n==1){r(x+144,y+88,15,11,0x5e483b);r(x+146,y+90,11,6,MINT);}
        for(int k=0;k<n;k++){
            var st=win.stations().get(k);int width=216/n,u=x+12+width*k;
            box(u,y+115,width-3,29,PINE,INK);
            int fill=st.progressPercent()*(width-9)/100;
            r(u+3,y+138,fill,4,MINT);
            m(st.idle()?"IDLE":(i>=4?s.orders.get(st.orderId()).pickupNumber().substring(3)+"  ":"")+st.remainingSeconds()+"s",u+width/2-2,y+135,15,CREAM);
        }
        m((s.open(i)?(i<4?"QUEUE "+win.customerQueue().size():"WAIT "+win.waitingOrders().size()):"PAUSED")+"    STOCK "+d.stock(),x+120,y+160,15,INK);
        box(x-2,y,244,36,a,INK);
        for(int k=0;k<12;k++){
            int u=x+k*20;
            r(u,y+28,20,14,INK);r(u+2,y+40,16,5,INK);
            r(u+1,y+28,18,12,k%2==0?b:0xffedbb);r(u+3,y+39,14,3,k%2==0?a:0xe1ba8b);
        }
        r(x+5,y+4,230,2,b);
        t(win.id(),x+11,y+23,17,CREAM);m(win.name(),x+119,y+24,19,0xfffcdf);
        t("CNY "+d.unitPrice(),x+189,y+23,16,CREAM);
        if(i>=4){
            for(int j=0;j<Math.min(4,win.waitingOrders().size());j++){
                int u=x+208-j*12; box(u,y+53,22,24,0xfff8db,WOOD);r(u+5,y+60,12,2,WOOD);r(u+5,y+65,9,2,WOOD);
            }
        }
    }
    void panel(boolean active){
        r(1104,80,336,747,0xfff6df);r(1104,80,5,747,WOOD);
        t("RUSH MONITOR",1131,119,23,PINE);t(active?"LIVE":"PAUSED",1347,117,15,0x287963);
        for(int i=0;i<4;i++){
            int x=1130+i%2*151,y=134+i/2*72;
            box(x,y,139,65,0xffeac2,0xedd09d);
            t(new String[]{"INSIDE","QUEUE","WAITING","STATIONS"}[i],x+11,y+22,15,WOOD);
            t(new String[]{""+s.inside(),""+s.walk,""+s.wait,""+s.busy+" / 11"}[i],x+11,y+53,24,PINE);
        }
        t("LAST 2 MINUTES",1130,307,18,PINE);

        int max=Math.max(10,s.samples.stream().flatMapToInt(java.util.Arrays::stream).max().orElse(1));
        for(int j=0;j<3;j++)r(1160,329+48*j,253,2,0xe4d0b2);
        t(""+max,1130,336,14,WOOD);t("0",1131,428,14,WOOD);
        for(int i=0;i<9;i++){
            int k=0;int[] xs=new int[121],ys=new int[121];
            for(var v:s.samples){xs[k]=1160+k*252/120;ys[k++]=425-v[i]*96/max;}
            int color=i==0?0x187763:accents[i-1];
            g.setColor(c(color));g.setStroke(new BasicStroke(i==0?3:1.5f));g.drawPolyline(xs,ys,k);
        }
        m("CUSTOMERS",1174,441,12,0x187763);
        for(int i=0;i<8;i++)t("W"+(i+1),1200+i*25,441,11,accents[i]);
        r(1130,446,281,2,0xe0be8f);
        t("PICKUP",1130,480,21,PINE);t("READY "+s.ready.size(),1324,478,16,WOOD);
        box(1129,495,289,80,PINE,INK);
        if(s.ready.isEmpty())m("WAITING FOR ORDERS",1274,541,18,MINT);
        for(int i=0;i<Math.min(4,s.ready.size());i++){
            var o=s.ready.get((i+((s.ready.size()>4?frame/100*4:0))%s.ready.size())%s.ready.size());
            m(o.pickupNumber(),1204+i%2*140,527+i/2*32,19,GOLD);
        }
        var w=s.win(sel);var d=w.menu().get(0);
        t(w.id()+"  "+w.name(),1130,616,23,PINE);t(s.open(sel)?"OPEN":"PAUSED",1351,614,16,s.open(sel)?0x147258:0xb24c2d);
        t(d.preparationSeconds()+"s per item    STOCK "+d.stock(),1130,651,17,WOOD);
        for(int i=0;i<w.stations().size();i++){
            var st=w.stations().get(i);
            t((sel<4?"STATION ":"STOVE ")+(i+1),1130,687+i*33,16,PINE);
            String detail="IDLE";
            if(!st.idle())detail=(sel<4?"CUSTOMER "+st.customerId().substring(3):s.orders.get(st.orderId()).pickupNumber())+"   "+st.progressPercent()+"%";
            t(detail,1210,687+i*33,16,PINE);
        }
        btn(1129,741,289,54,s.open(sel)?"PAUSE WINDOW":"OPEN WINDOW",s.open(sel)?0xb75235:0x247e64,CREAM);
    }
}
