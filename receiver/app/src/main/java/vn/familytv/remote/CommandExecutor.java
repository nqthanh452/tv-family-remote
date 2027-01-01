package vn.familytv.remote;
import java.net.URLEncoder;
import java.io.*;
import java.util.*;
import java.util.regex.*;

/** Maps only a finite, allowlisted TV command set to the transport. */
public final class CommandExecutor {
    public interface Transport { String run(String command)throws Exception; default boolean verifyChannel(int n)throws Exception{return false;} default int focusedChannel()throws Exception{return 0;} }
    public interface Delay { void sleep(long millis)throws InterruptedException; }
    private final Transport transport; private final Delay delay;
    public CommandExecutor(Transport transport){this(transport,Thread::sleep);}
    CommandExecutor(Transport transport,Delay delay){this.transport=transport;this.delay=delay;}
    private static final Map<String,String> KEYS=new HashMap<>(), APPS=new HashMap<>();
    static {String[][] keys={{"home","HOME"},{"back","BACK"},{"up","DPAD_UP"},{"down","DPAD_DOWN"},{"left","DPAD_LEFT"},{"right","DPAD_RIGHT"},{"ok","DPAD_CENTER"},{"enter","ENTER"},{"delete","DEL"},{"volume_up","VOLUME_UP"},{"volume_down","VOLUME_DOWN"},{"mute","VOLUME_MUTE"},{"play_pause","MEDIA_PLAY_PAUSE"}};for(String[] x:keys)KEYS.put(x[0],x[1]);String[][] apps={{"youtube","com.google.android.youtube.tv"},{"vtvgo","vn.vtv.vtvgotv"},{"netflix","com.netflix.mediaclient"},{"play","com.android.vending"},{"settings","com.android.tv.settings"},{"family","com.tvlauncher.family.v3"},{"dltivi","com.dinhlap.tivi"}};for(String[] x:apps)APPS.put(x[0],x[1]);}
    public String execute(String type,String value)throws Exception {if(type==null||value==null||value.length()>200)throw new IllegalArgumentException("Lệnh không hợp lệ.");switch(type){case "text":return execute(CommandParser.parse(value));case "status":return execute(new CommandParser.Command(CommandParser.Kind.STATUS,""));case "app":return execute(new CommandParser.Command(CommandParser.Kind.APP,value));case "key":return execute(new CommandParser.Command(CommandParser.Kind.KEY,value));case "channel":return execute(new CommandParser.Command(CommandParser.Kind.CHANNEL,value));default:throw new IllegalArgumentException("Lệnh không được hỗ trợ.");}}
    public String execute(CommandParser.Command c)throws Exception{switch(c.kind){case APP:app(c.value);return "Đã gửi lệnh mở ứng dụng.";case KEY:key(c.value);return "Đã gửi lệnh điều khiển.";case CHANNEL:if(!c.value.matches("[1-4]"))throw new IllegalArgumentException("Kênh chưa được hỗ trợ.");return channel(Integer.parseInt(c.value));case YOUTUBE_SEARCH:return search(c.value);case YOUTUBE_VIDEO:if(!c.value.matches("[A-Za-z0-9_-]{11}"))throw new IllegalArgumentException("Link YouTube không hợp lệ.");transport.run("am start -W -a android.intent.action.VIEW -d 'https://www.youtube.com/watch?v="+c.value+"' -p com.google.android.youtube.tv");return "Đã gửi link video tới YouTube.";case YOUTUBE_CHANNEL:if(!c.value.matches("/(?:@[A-Za-z0-9_.-]{3,40}|channel/UC[A-Za-z0-9_-]{20,30})"))throw new IllegalArgumentException("Địa chỉ kênh không hợp lệ.");transport.run("am start -W -a android.intent.action.VIEW -d 'https://www.youtube.com"+c.value+"' -p com.google.android.youtube.tv");return "Đã gửi địa chỉ kênh tới YouTube.";case STATUS:if(!transport.run("echo family_remote_ready").contains("family_remote_ready"))throw new IOException("TV unavailable");return "Đã kết nối TV Gia đình.";default:throw new IllegalArgumentException("Lệnh không hợp lệ.");}}
    private void key(String k)throws Exception{String code=KEYS.get(k);if(code==null)throw new IllegalArgumentException("Phím không hợp lệ.");transport.run("input keyevent KEYCODE_"+code);}
    private void app(String a)throws Exception{String p=APPS.get(a);if(p==null)throw new IllegalArgumentException("Ứng dụng không được hỗ trợ.");if(a.equals("vtvgo")){transport.run("am start -W -n vn.vtv.vtvgotv/com.vtvcab.activities.NewSplashActivity");return;}if(a.equals("family")){key("home");return;}if(a.equals("settings")){transport.run("am start -W -a android.settings.SETTINGS");return;}for(String cat:new String[]{"android.intent.category.LEANBACK_LAUNCHER","android.intent.category.LAUNCHER"}){String r=transport.run("cmd package resolve-activity --brief -a android.intent.action.MAIN -c "+cat+" -p "+p);for(String line:r.split("\n")){String v=line.trim();if(v.startsWith(p+"/")&&v.matches("[A-Za-z0-9_.$/]+")){transport.run("am start -W -n "+v);return;}}}throw new IllegalArgumentException("Ứng dụng này chưa được cài hoặc không mở được trên TV.");}
    private String search(String q)throws Exception{q=q.trim();if(q.isEmpty()||q.length()>160)throw new IllegalArgumentException("Tên chương trình không hợp lệ.");String encoded=URLEncoder.encode(q,"UTF-8");if(!encoded.matches("[A-Za-z0-9%+._*\\-]+"))throw new IllegalArgumentException("Tên chương trình không hợp lệ.");transport.run("am start -W -a android.intent.action.VIEW -d 'https://www.youtube.com/results?search_query="+encoded+"' -p com.google.android.youtube.tv");return "Đã gửi tìm kiếm YouTube: "+q;}
    private String foreground()throws Exception{return transport.run("dumpsys activity activities | grep mResumedActivity");}
    private String channel(int n)throws Exception{
        // VTVgo has no documented channel deep link; never claim playback from an unverified tap.
        // The actual TXP VTVgo home screen showed VTV1–4 on its first channel row.
        // A restart and focus move were observed manually in the earlier trial.
        transport.run("am force-stop vn.vtv.vtvgotv");app("vtvgo");boolean ready=false;
        for(int i=0;i<15;i++){if(foreground().contains("vn.vtv.vtvgotv/com.vtvcab.activities.SHomeActivity")){ready=true;break;}delay.sleep(1000);}
        if(!ready)return "VTVgo chưa tải trang chủ; bạn có thể dùng remote để chọn kênh.";
        delay.sleep(4500);if(!foreground().contains("SHomeActivity"))return "VTVgo không ở màn hình chọn kênh.";
        key("down");delay.sleep(650);for(int i=1;i<n;i++){key("right");delay.sleep(500);}
        // Read accessibility focus if the app exposes a channel label. No browsing or content itself is captured.
        String xml="";try{xml=transport.run("uiautomator dump --compressed /data/local/tmp/tv_family_focus.xml >/dev/null 2>&1; cat /data/local/tmp/tv_family_focus.xml; rm -f /data/local/tmp/tv_family_focus.xml");}catch(Exception ignored){}
        boolean verifiedFocus=false;
        for(String node:xml.split("<node")){if(node.contains("focused=\"true\"")&&Pattern.compile("(?i)(?:text|content-desc)=\"[^\"]*VTV\\s*"+n+"(?:\\D|$)").matcher(node).find()){verifiedFocus=true;break;}}
        System.out.println("FamilyRemote channel XML length "+xml.length()+" menu "+xml.contains("rv_menu"));
        if(!verifiedFocus&&xml.contains("resource-id=\"vn.vtv.vtvgotv:id/rv_menu\"")&&xml.contains("bounds=\"[0,0][1280,720]\""))try{int actual=transport.focusedChannel();if(actual>0&&actual!=n){for(int i=0;i<Math.abs(actual-n);i++){key(actual<n?"right":"left");delay.sleep(550);}actual=transport.focusedChannel();}verifiedFocus=actual==n||transport.verifyChannel(n);System.out.println("FamilyRemote visual verification: "+verifiedFocus);}catch(Exception ignored){System.out.println("FamilyRemote visual check exception "+ignored.getClass().getSimpleName()+": "+ignored.getMessage());}
        if(!verifiedFocus)return "Đã đưa VTVgo tới hàng kênh. Chưa xác nhận ô VTV"+n+"; hãy xem TV và bấm OK nếu đúng.";
        key("ok");delay.sleep(1800);if(!foreground().contains("vn.vtv.vtvgotv/com.capital.activity.MPlayActivity"))return "Đã chọn VTV"+n+", chưa thấy trình phát mở.";
        return "Đã chọn VTV"+n+" và mở trình phát VTVgo. Nếu còn loading, hãy chờ luồng phát.";
    }
}
