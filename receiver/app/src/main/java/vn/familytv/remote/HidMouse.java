package vn.familytv.remote;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** Private, persistent ADB loopback channel to Android's documented HID input tool.
 * Only a standard relative mouse descriptor and bounded movement/button reports are accepted. */
public final class HidMouse implements Closeable {
    private static final int PORT=5555, LOCAL_ID=1;
    private static final String REGISTER="{\"id\":21,\"command\":\"register\",\"name\":\"TV Family Mouse\",\"vid\":4660,\"pid\":22137,\"bus\":\"usb\",\"descriptor\":[5,1,9,2,161,1,9,1,161,0,5,9,25,1,41,3,21,0,37,1,149,3,117,1,129,2,149,1,117,5,129,3,5,1,9,48,9,49,9,56,21,129,37,127,117,8,149,3,129,6,192,192]}";
    private Socket sock; private DataInputStream in; private OutputStream out; private int remoteId;
    public synchronized String execute(String value)throws Exception {
        if(value==null||value.length()>60)throw new IllegalArgumentException("Lệnh chuột không hợp lệ.");
        String[] v=value.split(":",-1);int dx=0,dy=0,wheel=0;
        if(v.length==3&&v[0].equals("move")){dx=bounded(v[1],400);dy=bounded(v[2],400);}
        else if(v.length==2&&v[0].equals("scroll")){wheel=bounded(v[1],20);}
        else if(v.length!=1||!(v[0].equals("click")||v[0].equals("right")||v[0].equals("double")))throw new IllegalArgumentException("Lệnh chuột không hợp lệ.");
        try{ensure();if(v[0].equals("move")){while(dx!=0||dy!=0){int x=clamp(dx,-127,127),y=clamp(dy,-127,127);report(0,x,y,0);dx-=x;dy-=y;}}
            else if(v[0].equals("scroll"))report(0,0,0,wheel);
            else {int b=v[0].equals("right")?2:1;click(b);if(v[0].equals("double")){Thread.sleep(80);click(b);}}
            return "Chuột TV đã nhận lệnh.";
        }catch(Exception e){close();throw e;}
    }
    private static int bounded(String v,int max){try{int n=Integer.parseInt(v);if(n<-max||n>max)throw new NumberFormatException();return n;}catch(NumberFormatException e){throw new IllegalArgumentException("Di chuyển chuột vượt giới hạn.");}}
    private static int clamp(int n,int low,int high){return Math.max(low,Math.min(high,n));}
    private void click(int b)throws Exception{report(b,0,0,0);Thread.sleep(45);report(0,0,0,0);}
    private void report(int b,int x,int y,int scroll)throws Exception{send("{\"id\":21,\"command\":\"report\",\"report\":["+b+","+(x&255)+","+(y&255)+","+(scroll&255)+"]}");}
    private void ensure()throws Exception{
        if(sock!=null&&!sock.isClosed())return;sock=new Socket();sock.connect(new InetSocketAddress("127.0.0.1",PORT),2000);sock.setSoTimeout(3000);in=new DataInputStream(sock.getInputStream());out=sock.getOutputStream();
        AdbLocal.write(out,AdbLocal.CNXN,0x01000000,4096,AdbLocal.bytes("host::"));AdbLocal.Packet p=AdbLocal.read(in);if(p.c!=AdbLocal.CNXN)throw new IOException("HID transport not authorized");
        AdbLocal.write(out,AdbLocal.OPEN,LOCAL_ID,0,AdbLocal.bytes("shell:hid -"));p=AdbLocal.read(in);if(p.c!=AdbLocal.OKAY||p.b!=LOCAL_ID)throw new IOException("HID unavailable");remoteId=p.a;
        send(REGISTER);Thread.sleep(800);
    }
    private void send(String json)throws Exception{
        AdbLocal.write(out,AdbLocal.WRTE,LOCAL_ID,remoteId,(json+"\n").getBytes(StandardCharsets.UTF_8));
        for(int i=0;i<30;i++){AdbLocal.Packet p=AdbLocal.read(in);if(p.c==AdbLocal.OKAY&&p.b==LOCAL_ID)return;if(p.c==AdbLocal.WRTE&&p.b==LOCAL_ID){AdbLocal.write(out,AdbLocal.OKAY,LOCAL_ID,p.a,new byte[0]);}else if(p.c==AdbLocal.CLSE)throw new IOException("HID channel closed");else throw new IOException("Unexpected HID response");}throw new IOException("HID response limit");
    }
    @Override public synchronized void close(){try{if(out!=null&&remoteId!=0)AdbLocal.write(out,AdbLocal.CLSE,LOCAL_ID,remoteId,new byte[0]);}catch(Exception ignored){}try{if(sock!=null)sock.close();}catch(Exception ignored){}sock=null;in=null;out=null;remoteId=0;}
}
