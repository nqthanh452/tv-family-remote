package vn.familytv.remote;
import java.net.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;

/** Experimental transport for the owner's existing loopback ADB-enabled TV only. */
public final class AdbLocal implements CommandExecutor.Transport {
    private final int port;
    public AdbLocal(){this(5555);} AdbLocal(int testPort){port=testPort;}
    static int code(String s){return ByteBuffer.wrap(s.getBytes(StandardCharsets.US_ASCII)).order(ByteOrder.LITTLE_ENDIAN).getInt();}
    static final int CNXN=code("CNXN"),AUTH=code("AUTH"),OPEN=code("OPEN"),OKAY=code("OKAY"),WRTE=code("WRTE"),CLSE=code("CLSE");
    static final class Packet { final int c,a,b;final byte[] data;Packet(int c,int a,int b,byte[] data){this.c=c;this.a=a;this.b=b;this.data=data;} }
    static void write(OutputStream out,int c,int a,int b,byte[] body)throws IOException{int sum=0;for(byte x:body)sum+=x&255;ByteBuffer h=ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);h.putInt(c).putInt(a).putInt(b).putInt(body.length).putInt(sum).putInt(c^-1);out.write(h.array());out.write(body);out.flush();}
    static Packet read(DataInputStream in)throws IOException{byte[] h=new byte[24];in.readFully(h);ByteBuffer b=ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);int c=b.getInt(),a=b.getInt(),d=b.getInt(),len=b.getInt();b.getInt();if(b.getInt()!=(c^-1)||len<0||len>1048576)throw new IOException("Invalid ADB packet");byte[] body=new byte[len];in.readFully(body);return new Packet(c,a,d,body);}
    static byte[] bytes(String s){return (s+"\0").getBytes(StandardCharsets.UTF_8);}
    @Override public boolean verifyChannel(int n)throws Exception {if(!run("dumpsys package vn.vtv.vtvgotv | grep versionCode= | head -1").contains("versionCode=316 "))return false;return ChannelVisualVerifier.verify(run(ChannelVisualVerifier.CAPTURE),n);}
    @Override public int focusedChannel()throws Exception {if(!run("dumpsys package vn.vtv.vtvgotv | grep versionCode= | head -1").contains("versionCode=316 "))return 0;String b=run(ChannelVisualVerifier.CAPTURE);for(int n=1;n<=4;n++)if(ChannelVisualVerifier.verify(b,n))return n;return 0;}
    @Override public synchronized String run(String command)throws Exception {try(Socket s=new Socket()){s.connect(new InetSocketAddress("127.0.0.1",port),2500);s.setSoTimeout(15000);DataInputStream in=new DataInputStream(s.getInputStream());OutputStream out=s.getOutputStream();write(out,CNXN,0x01000000,4096,bytes("host::"));Packet p=read(in);if(p.c==AUTH)throw new IOException("ADB requires authorization; no automatic bypass");if(p.c!=CNXN)throw new IOException("ADB handshake failed");write(out,OPEN,1,0,bytes("shell:"+command));ByteArrayOutputStream result=new ByteArrayOutputStream();for(int i=0;i<(command.equals(ChannelVisualVerifier.CAPTURE)?8192:1024);i++){p=read(in);if(p.c==OKAY){if(p.b!=1)throw new IOException("Wrong channel");}else if(p.c==WRTE){if(p.b!=1||result.size()+p.data.length>(command.equals(ChannelVisualVerifier.CAPTURE)?524288:262144))throw new IOException("Invalid output");result.write(p.data);write(out,OKAY,1,p.a,new byte[0]);}else if(p.c==CLSE){write(out,CLSE,1,p.a,new byte[0]);String r=result.toString("UTF-8");if(r.contains("Error:")||r.contains("Exception occurred"))throw new IOException("TV command did not complete");return r;}else throw new IOException("Invalid command response");}throw new IOException("ADB response limit");}}
}
