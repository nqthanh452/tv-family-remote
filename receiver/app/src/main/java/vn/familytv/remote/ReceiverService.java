package vn.familytv.remote;
import android.app.*;import android.content.*;import android.os.*;import android.util.Log;
import java.io.*;import java.net.*;import java.security.*;import java.util.concurrent.*;import javax.net.ssl.*;

/** Local TLS only. The device-specific certificate file is provisioned privately after installation. */
public class ReceiverService extends Service {
    static final String CERT_FILENAME="receiver.p12"; static final char[] CERT_PASSWORD="family-local".toCharArray();
    private final HidMouse mouse=new HidMouse();private final AdbLocal adb=new AdbLocal();private final CommandExecutor executor=new CommandExecutor(adb);
    private LgRemote lg; private volatile SSLServerSocket server;private volatile boolean running=false;private final ExecutorService workers=new ThreadPoolExecutor(2,3,10,TimeUnit.SECONDS,new ArrayBlockingQueue<>(8));
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int startId){if(!running){running=true;NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("remote","TV Gia đình Remote",NotificationManager.IMPORTANCE_LOW));Notification notification=new Notification.Builder(this,"remote").setContentTitle("TV Gia đình Remote").setContentText("Chờ lệnh từ điện thoại đã ghép nối").setSmallIcon(android.R.drawable.ic_media_play).build();startForeground(71,notification);new Thread(this::listen,"family-https").start();}return START_STICKY;}
    @Override public void onDestroy(){running=false;try{if(server!=null)server.close();}catch(Exception ignored){}mouse.close();if(lg!=null)lg.close();workers.shutdownNow();super.onDestroy();}
    String localHost(){java.util.List<String> names=new java.util.ArrayList<>();try(BufferedReader br=new BufferedReader(new FileReader(new File(getFilesDir(),"local-host.txt")))){String n;while((n=br.readLine())!=null&&names.size()<4){if(n.matches("[a-z0-9-]{1,63}\\.duckdns\\.org"))names.add(n+":8443");}}catch(Exception ignored){}return String.join(",",names);}
    byte[] readAsset(String name)throws IOException{try(InputStream in=getAssets().open(name);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>262144)throw new IOException("asset too large");}return out.toByteArray();}}
    private String dispatch(String type,String value)throws Exception{
        if(type.startsWith("lg_")){if(lg==null)lg=new LgRemote(new File(getFilesDir(),"lg-private.json"));return lg.execute(type.substring(3),value);}
        if(type.equals("pointer"))return mouse.execute(value);
        if(type.equals("keyboard")){
            if(value==null||value.isEmpty()||value.length()>160||value.matches("(?s).*[\\x00-\\x1f].*"))throw new IllegalArgumentException("Văn bản không hợp lệ.");
            // YouTube TV accepts physical keyboard input but not clipboard paste on this device.
            boolean simplified=false;
            if(!value.matches("[\\x20-\\x7e]+")&&adb.run("dumpsys activity activities | grep mResumedActivity").contains("com.google.android.youtube.tv")){
                String plain=java.text.Normalizer.normalize(value,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","").replace('đ','d').replace('Đ','D');
                if(plain.matches("[A-Za-z0-9 .,_!?':@-]+")){value=plain;simplified=true;}
            }
            // Android input text supports standard ASCII. Clipboard enables Unicode in apps that accept paste.
            if(value.matches("[A-Za-z0-9 .,_!?"+"'"+":@-]+")&&!value.contains("%")){
                String escaped=value.replace(" ","%s").replace("'","'\\''");adb.run("input text '"+escaped+"'");return simplified?"Đã gửi chữ không dấu; dùng Tìm YouTube để giữ dấu.":"Đã gửi chữ tới ô đang chọn.";
            }
            android.content.ClipboardManager cb=getSystemService(android.content.ClipboardManager.class);
            cb.setPrimaryClip(android.content.ClipData.newPlainText("TV Family Remote",value));
            adb.run("input keyevent KEYCODE_PASTE");return "Đã gửi lệnh dán chữ; ứng dụng cần hỗ trợ dán.";
        }
        return executor.execute(type,value);
    }
    private void listen(){try{File cert=new File(getFilesDir(),CERT_FILENAME);KeyStore ks=KeyStore.getInstance("PKCS12");try(InputStream in=new FileInputStream(cert)){ks.load(in,CERT_PASSWORD);}KeyManagerFactory km=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());km.init(ks,CERT_PASSWORD);SSLContext ssl=SSLContext.getInstance("TLS");ssl.init(km.getKeyManagers(),null,new SecureRandom());server=(SSLServerSocket)ssl.getServerSocketFactory().createServerSocket();server.setReuseAddress(true);server.bind(new InetSocketAddress(8443));Gateway gateway=new Gateway(PairActivity.token(this),this::dispatch,localHost(),this::readAsset);Log.i("FamilyRemote","HTTPS listening locally");while(running){SSLSocket c=(SSLSocket)server.accept();if(!c.getInetAddress().isSiteLocalAddress()&&!c.getInetAddress().isLoopbackAddress()){c.close();continue;}try{workers.submit(()->{try(SSLSocket socket=c){socket.setSoTimeout(5000);gateway.handle(socket.getInputStream(),socket.getOutputStream());}catch(IOException ignored){}});}catch(RejectedExecutionException e){c.close();}}}catch(Exception e){Log.e("FamilyRemote","Receiver unavailable",e);stopSelf();}}
}
