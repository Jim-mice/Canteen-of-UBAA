package canteen.pixel;

import java.awt.*;
import java.util.HashMap;

/** Original tiny sprites. Coordinates are logical pixels, rendered without smoothing. */
class PixelArt {
    Graphics2D g;
    static final int INK=0x392937,WOOD=0x773e31,GOLD=0xffc963,CREAM=0xfff3d3,PINE=0x183d3e,MINT=0x73d5ab;
    final HashMap<Integer,Color> palette=new HashMap<>();
    Color c(int n){return palette.computeIfAbsent(n,Color::new);}
    void r(int x,int y,int w,int h,int n){g.setColor(c(n));g.fillRect(x,y,w,h);}
    void box(int x,int y,int w,int h,int fill,int edge){
        r(x+3,y,w-6,h,edge);r(x,y+3,w,h-6,edge);
        r(x+3,y+3,w-6,h-6,fill);
    }
    void sprite(int x,int y,int s,String[] rows,int...colors){
        for(int j=0;j<rows.length;j++)for(int i=0;i<rows[j].length();i++){
            int k=rows[j].charAt(i)-'0';
            if(k>=0)r(x+i*s,y+j*s,s,s,colors[k]);
        }
    }
    static final String[] HEAD={
        "....000000....","..0011112200..",".011122222210.",".011222221110.",
        "01111111111110","01111331113310","01113333133310","01103333333010",
        ".0133033330310",".0333033330330","..04433333440.","...033333330..","....000000...."};
    static final String[] HAT={"....000000....","..0033333300..",".033333333330.","03333333333330","03333333333330",".022222222220.","..0333333330..","..0000000000.."};
    static final String[] TREE={".....0000.....","...00223200...","..0233222220..",".032222321220.","02231221322210","01221112212320",
    ".011221321210.","..0011111100..",".....0440.....","..0000000000..","..0555555550..","...06555560...","...06666660...","....000000...."};
    static final int[] shirts={0xdc6551,0x5ba2b3,0xeab03c,0x8876c1,0x62ae86,0xdc8297,0x4575b3,0xdb7d41,0x8baf4a};
    static final int[] hair={0x48303a,0x633935,0x293044,0x9d5335,0x3c2934,0xb8773a};
    void person(int x,int y,int n,int step,boolean chef,boolean carry){
        int s=3,top=y-60-(step!=0?2:0),shirt=chef?0xfff4dd:shirts[n%9],h=hair[(n*7)%6];
        if(!chef){r(x-16,y-4,32,6,0xc79572);r(x-21,y-2,42,3,0xc79572);}
        r(x-12,y-12,9,12-(step==1?4:0),INK);r(x+3,y-12,9,12-(step==2?4:0),INK);
        r(x-10,y-4,7,3,0x63444a);r(x+5,y-4,7,3,0x63444a);
        if(!chef&&n%3==1){box(x-21,top+16,42,34,h,INK);}
        box(x-16,top+34,32,20,shirt,INK);
        r(x-10,top+48,20,3,chef?0xc86541:0xffe1a3);
        r(x-15,top+43,4,6,0xffc58e);r(x+11,top+43,4,6,0xffc58e);
        if(n%3==0&&!chef){r(x-9,top+38,3,10,INK);r(x+6,top+38,3,10,INK);}
        sprite(x-21,top,3,HEAD,INK,h,h+0x22170e,n%4==0?0xe9a475:0xffcf9f,0xed886f);
        if(chef)sprite(x-21,top-14,3,HAT,INK,INK,0xdccbb7,0xfff9e7);
        else if(n%4==0)box(x-13,top-2,26,10,shirt,INK);
        else if(n%3==1){r(x+10,top+10,8,6,0xffc03a);r(x+13,top+7,3,12,0xffefe0);}
        if(carry)food(x,top+49,n%8,2);
    }
    void tree(int x,int y,int s){
        sprite(x-7*s,y-14*s,s,TREE,0x4b4130,0x397356,0x79aa51,0xc1d662,0x8e563a,0xffedc9,0xd59262);
    }
    static final String[] BOWL={".............","...0000000...","..055422550..",".03235543220.","0533254253530","0111111111110",".06111111160.",".06611111660.","..066666660..","...0000000...","....01110....","....00000...."};
    void food(int x,int y,int i,int s){
        int col=new int[]{0xe68a2d,0x65a64c,0xfff8d5,0xeb7751,0xffd968,0xffefbf,0xbf5831,0xe86c33}[i];
        if(i==0){
            box(x-7*s,y-4*s,14*s,8*s,0xe49738,INK);
            r(x-5*s,y-3*s,10*s,5*s,0xffcf65);
            for(int k=0;k<5;k++)r(x+(k*2-5)*s,y+(k*7%4-2)*s,s,s,WOOD);
        }else{
            sprite(x-6*s,y-6*s,s,BOWL,INK,i==7?0xa65b34:0xfff6df,col,0x83b735,0xdd5334,col,i==7?0x673634:0x88b5b1);
            if(i==4||i==5)for(int j=0;j<5;j++)r(x+(3+j)*s,y-(4+j)*s,s*2,s,WOOD);
        }
    }
    void plantbox(int x,int y,int w){
        box(x,y,w,25,0xba7041,WOOD);r(x+4,y+3,w-8,5,0xf3b460);
        for(int i=0;i<w-19;i+=16){
            box(x+i,y-11-i%3,20,20,0x427750,0x345c46);
            r(x+i+3,y-10,11,8,0x82af52);r(x+i+6,y-13,6,6,i%3==0?0xffbd57:0xfff4cb);
        }
    }
}
