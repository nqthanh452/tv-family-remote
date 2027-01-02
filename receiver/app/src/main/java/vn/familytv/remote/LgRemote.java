package vn.familytv.remote;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.*;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;
import org.json.JSONObject;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

/** Local LG webOS transport. Owner-approved key and exact certificate pin are provisioned separately. */
public final class LgRemote implements Closeable {
    private final File config;
    private JSONObject settings; private String host; private SSLContext tls;
    private Wire control, pointer; private int sequence;
    private static final Map<String,String> APPS=new HashMap<>(), KEYS=new HashMap<>();
    static {
        String[][] apps={{"youtube","youtube.leanback.v4"},{"netflix","netflix"},{"vtvgo","com.vtvgotv.app"},{"settings","com.palm.app.settings"}};
        for(String[] a:apps) APPS.put(a[0],a[1]);
        String[][] keys={{"home","HOME"},{"back","BACK"},{"up","UP"},{"down","DOWN"},{"left","LEFT"},{"right","RIGHT"},{"ok","ENTER"},{"volume_up","VOLUMEUP"},{"volume_down","VOLUMEDOWN"},{"mute","MUTE"}};
        for(String[] a:keys) KEYS.put(a[0],a[1]);
    }
    public LgRemote(File config){this.config=config;}
    private static final class Wire extends WebSocketClient {
        final BlockingQueue<String> messages=new LinkedBlockingQueue<>(32);
        Wire(URI u,SSLSocketFactory f){super(u);setSocketFactory(f);setConnectionLostTimeout(30);}
        // The TV uses a device-specific certificate rather than a public DNS certificate.
        // The trust manager below verifies its exact SHA-256 fingerprint instead of DNS hostname.
        @Override protected void onSetSSLParameters(SSLParameters p){p.setEndpointIdentificationAlgorithm(null);}
        @Override public void onOpen(ServerHandshake h){}
        @Override public void onMessage(String s){if(s.length()<=1048576)messages.offer(s);}
        @Override public void onClose(int c,String r,boolean remote){}
        @Override public void onError(Exception e){}
    }
    private void load()throws Exception{
        if(settings!=null)return;
        if(!config.isFile()||config.length()>32768)throw new IllegalArgumentException("TV LG chưa được ghép nối.");
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        try(InputStream in=new FileInputStream(config)){byte[] chunk=new byte[4096];int n;while((n=in.read(chunk))!=-1)b.write(chunk,0,n);}
        JSONObject j=new JSONObject(b.toString("UTF-8"));String ip=j.getString("host");
        if(!ip.matches("(?:192\\.168\\.\\d{1,3}\\.\\d{1,3}|10\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}|172\\.(?:1[6-9]|2[0-9]|3[01])\\.\\d{1,3}\\.\\d{1,3})")||!InetAddress.getByName(ip).isSiteLocalAddress()) throw new IOException("Invalid local TV address");
        String pin=j.getString("fingerprint").toLowerCase(Locale.ROOT).replace(":","");
        if(!pin.matches("[0-9a-f]{64}"))throw new IOException("Invalid certificate pin");
        SSLContext context=SSLContext.getInstance("TLS");
        context.init(null,new TrustManager[]{new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] c,String a)throws CertificateException{throw new CertificateException("Not a client trust store");}
            public void checkServerTrusted(X509Certificate[] c,String a)throws CertificateException{
                try{if(c==null||c.length==0)throw new CertificateException("Missing TV certificate");byte[] hash=MessageDigest.getInstance("SHA-256").digest(c[0].getEncoded());StringBuilder h=new StringBuilder();for(byte v:hash)h.append(String.format(Locale.ROOT,"%02x",v&255));if(!MessageDigest.isEqual(pin.getBytes(StandardCharsets.US_ASCII),h.toString().getBytes(StandardCharsets.US_ASCII)))throw new CertificateException("TV identity changed");}
                catch(CertificateException e){throw e;}catch(Exception e){throw new CertificateException(e);}
            }
        }},new SecureRandom());settings=j;host=ip;tls=context;
    }
    private Wire connect(URI uri)throws Exception{
        if(!"wss".equals(uri.getScheme())||!host.equals(uri.getHost())||uri.getPort()!=3001||uri.getUserInfo()!=null)throw new IOException("Unexpected LG socket");
        Wire w=new Wire(uri,tls.getSocketFactory());if(!w.connectBlocking(2500,TimeUnit.MILLISECONDS)){w.close();throw new IOException("LG connection unavailable");}return w;
    }
    private JSONObject response(Wire w,String id,boolean register)throws Exception{
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(4);
        while(System.nanoTime()<deadline){String s=w.messages.poll(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS);if(s==null)break;JSONObject j=new JSONObject(s);if(!id.equals(j.optString("id")))continue;String type=j.optString("type");JSONObject p=j.optJSONObject("payload");if(register){if("registered".equals(type))return p;if(p!=null&&"PROMPT".equals(p.optString("pairingType")))throw new IllegalArgumentException("LG yêu cầu ghép nối lại trên TV.");}else if("response".equals(type)&&p!=null&&p.optBoolean("returnValue",true))return p;if("error".equals(type)||(!register&&p!=null&&!p.optBoolean("returnValue",true)))throw new IllegalArgumentException("TV LG không hỗ trợ thao tác này.");}
        throw new IOException("LG response timeout");
    }
    private void ensure()throws Exception{
        load();if(control!=null&&control.isOpen())return;
        close();control=connect(new URI("wss://"+host+":3001/"));
        String id="register_"+(++sequence);
        control.send(new JSONObject().put("id",id).put("type","register").put("payload",settings.getJSONObject("register")).toString());
        try{response(control,id,true);}catch(Exception e){close();throw e;}
    }
    private JSONObject call(String uri,JSONObject payload)throws Exception{
        ensure();String id="command_"+(++sequence);
        JSONObject j=new JSONObject().put("id",id).put("type","request").put("uri","ssap://"+uri);if(payload!=null)j.put("payload",payload);
        control.send(j.toString());return response(control,id,false);
    }
    private void pointer(String command)throws Exception{
        ensure();if(pointer==null||!pointer.isOpen()){JSONObject p=call("com.webos.service.networkinput/getPointerInputSocket",null);pointer=connect(new URI(p.getString("socketPath")));}
        pointer.send(command+"\n\n");
    }
    private void button(String name)throws Exception{pointer("type:button\nname:"+name);}
    private static String validateText(String s){if(s==null||s.trim().isEmpty()||s.length()>160||s.matches("(?s).*[\\x00-\\x1f].*"))throw new IllegalArgumentException("Văn bản không hợp lệ.");return s;}
    private static int bounded(String s,int max){try{int n=Integer.parseInt(s);if(Math.abs((long)n)>max)throw new Exception();return n;}catch(Exception e){throw new IllegalArgumentException("Lệnh chuột không hợp lệ.");}}
    private String move(String value)throws Exception{
        String[] v=value.split(":",-1);
        if(v.length==3&&v[0].equals("move"))pointer("type:move\ndx:"+bounded(v[1],400)+"\ndy:"+bounded(v[2],400)+"\ndown:0");
        else if(v.length==2&&v[0].equals("scroll"))pointer("type:scroll\ndx:0\ndy:"+bounded(v[1],20));
        else if(v.length==1&&v[0].equals("click"))pointer("type:click");
        else if(v.length==1&&v[0].equals("double")){pointer("type:click");Thread.sleep(80);pointer("type:click");}
        else throw new IllegalArgumentException("Lệnh chuột không hợp lệ.");
        return "Chuột LG đã nhận lệnh.";
    }
    private void app(String value)throws Exception{
        if(value.equals("family")){button("HOME");return;}
        String id=APPS.get(value);if(id==null)throw new IllegalArgumentException("Ứng dụng không có trên LG.");
        call("system.launcher/launch",new JSONObject().put("id",id));
    }
    private String key(String value)throws Exception{
        if(value.equals("delete"))call("com.webos.service.ime/deleteCharacters",new JSONObject().put("count",1));
        else if(value.equals("enter"))call("com.webos.service.ime/sendEnterKey",null);
        else if(value.equals("play_pause"))throw new IllegalArgumentException("Dùng nút điều hướng để phát/tạm dừng trên LG.");
        else{String name=KEYS.get(value);if(name==null)throw new IllegalArgumentException("Phím không được hỗ trợ.");button(name);}
        return "Đã gửi lệnh tới LG.";
    }
    public synchronized String execute(String type,String value)throws Exception{
        if(value==null||value.length()>200)throw new IllegalArgumentException("Lệnh không hợp lệ.");
        try {
            switch(type){
                case "status":ensure();call("audio/getVolume",null);return "Đã kết nối TV LG.";
                case "pointer":return move(value);
                case "keyboard":call("com.webos.service.ime/insertText",new JSONObject().put("text",validateText(value)).put("replace",0));return "Đã gửi chữ tới ô đang chọn trên LG.";
                case "app":app(value);return "Đã mở ứng dụng trên LG.";
                case "key":return key(value);
                case "channel":if(!value.matches("[1-4]"))throw new IllegalArgumentException("Kênh chưa hỗ trợ.");app("vtvgo");return "Đã mở VTVgo. Trên LG, hãy chọn VTV"+value+" bằng bàn rê.";
                case "text":
                    CommandParser.Command c=CommandParser.parse(value);
                    switch(c.kind){
                        case APP:return execute("app",c.value);
                        case KEY:return execute("key",c.value);
                        case CHANNEL:return execute("channel",c.value);
                        case YOUTUBE_SEARCH:validateText(c.value);call("system.launcher/launch",new JSONObject().put("id",APPS.get("youtube")).put("params",new JSONObject().put("contentTarget","q="+URLEncoder.encode(c.value,"UTF-8").replace("+","%20"))));return "Đã gửi tìm kiếm YouTube tới LG: "+c.value;
                        default:throw new IllegalArgumentException("Lệnh này chưa được kiểm chứng trên LG.");
                    }
                default:throw new IllegalArgumentException("Lệnh không được hỗ trợ.");
            }
        }catch(IllegalArgumentException e){throw e;}catch(Exception e){close();throw e;}
    }
    @Override public synchronized void close(){if(pointer!=null)pointer.close();if(control!=null)control.close();pointer=null;control=null;}
}
