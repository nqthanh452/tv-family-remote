package vn.familytv.remote;

import java.net.URI;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.*;

/** A deterministic Vietnamese intent parser. Unknown requests never become shell commands. */
public final class CommandParser {
    public enum Kind { APP, KEY, CHANNEL, YOUTUBE_SEARCH, YOUTUBE_VIDEO, YOUTUBE_CHANNEL, STATUS }
    public static final class Command {
        public final Kind kind; public final String value;
        public Command(Kind kind,String value){this.kind=kind;this.value=value;}
        @Override public String toString(){return kind+":"+value;}
    }
    private static Command c(Kind kind,String value){return new Command(kind,value);}
    static String fold(String s){return Normalizer.normalize(s.toLowerCase(Locale.ROOT).replace('đ','d'),Normalizer.Form.NFD).replaceAll("\\p{M}","");}
    private static final Pattern MARKER=Pattern.compile("\\b(tim(?:\\s+kiem)?|xem|nghe|phat|bat(?:\\s+bai)?|mo(?:\\s+bai)?)\\s+");
    private static final Pattern GENERIC=Pattern.compile("^(?:bai hat|bai nhac|ca khuc|chuong trinh|video|clip|bo phim|phim|bai)\\s+");
    private static final Pattern POLITE=Pattern.compile("\\s+(?:di|nhe|nha|giup (?:toi|minh|me|bo)|cho (?:toi|minh|me|bo))\\s*[.!?]*$");
    private static String trimQuery(String source){String q=source.trim().replaceAll("^[,:;.\\s]+|[,;:.!?\\s]+$","");Matcher m=GENERIC.matcher(fold(q));if(m.find())q=q.substring(m.end()).trim();m=POLITE.matcher(fold(q));if(m.find())q=q.substring(0,m.start()).trim();return q;}
    static String channelPath(String input){String s=input.trim();if(s.matches("@[A-Za-z0-9_.-]{3,40}"))return "/"+s;try{URI u=new URI(s);String h=u.getHost(),p=u.getPath();if(!"https".equalsIgnoreCase(u.getScheme())||h==null||u.getUserInfo()!=null||u.getPort()!=-1||u.getRawQuery()!=null||u.getRawFragment()!=null)return null;if(!(h.equalsIgnoreCase("youtube.com")||h.equalsIgnoreCase("www.youtube.com")||h.equalsIgnoreCase("m.youtube.com")))return null;return p!=null&&p.matches("/(?:@[A-Za-z0-9_.-]{3,40}|channel/UC[A-Za-z0-9_-]{20,30})")?p:null;}catch(Exception ex){return null;}}
    static String videoId(String input){try{URI u=new URI(input.trim());String host=u.getHost();if(u.getScheme()==null||!u.getScheme().equalsIgnoreCase("https")||host==null||u.getUserInfo()!=null||u.getPort()!=-1)return null;String id=null;if(host.equalsIgnoreCase("youtu.be")){String p=u.getPath();if(p!=null&&p.matches("/[A-Za-z0-9_-]{11}"))id=p.substring(1);}else if(host.equalsIgnoreCase("youtube.com")||host.equalsIgnoreCase("www.youtube.com")||host.equalsIgnoreCase("m.youtube.com")){if("/watch".equals(u.getPath())&&u.getRawQuery()!=null){for(String p:u.getRawQuery().split("&"))if(p.startsWith("v="))id=p.substring(2);}}return id!=null&&id.matches("[A-Za-z0-9_-]{11}")?id:null;}catch(Exception e){return null;}}
    public static Command parse(String raw){if(raw==null||raw.trim().isEmpty()||raw.length()>200)throw new IllegalArgumentException("Hãy nói một yêu cầu ngắn.");raw=Normalizer.normalize(raw.trim(),Normalizer.Form.NFC);String n=fold(raw);String id=videoId(raw);if(id!=null)return c(Kind.YOUTUBE_VIDEO,id);String chPath=channelPath(raw);if(chPath!=null)return c(Kind.YOUTUBE_CHANNEL,chPath);
        int yt=n.indexOf("youtube");if(yt>=0){String before=raw.substring(0,yt).trim();String after=raw.substring(yt+7).trim();String af=fold(after);Matcher marker=MARKER.matcher(af);String q="";if(marker.find())q=trimQuery(after.substring(marker.end()));else if(!after.isEmpty()&&!af.matches("[,.!? ]*(di|nha|nhe|giup toi|cho toi|giup minh|cho minh|giup me|cho me)?[.!? ]*")){q=trimQuery(after.replaceFirst("^[,: ]+",""));}
            if(q.isEmpty()){String bf=fold(before);Matcher bm=MARKER.matcher(bf);if(bm.find()&&bf.endsWith("tren")){String candidate=before.substring(bm.end(),before.length()-4).trim();q=trimQuery(candidate);}}
            if(!q.isEmpty()){String v=videoId(q);if(v!=null)return c(Kind.YOUTUBE_VIDEO,v);String path=channelPath(q);if(path!=null)return c(Kind.YOUTUBE_CHANNEL,path);if(q.length()>160)throw new IllegalArgumentException("Tên chương trình quá dài.");return c(Kind.YOUTUBE_SEARCH,q);}return c(Kind.APP,"youtube");}
        String vtv=n.replaceAll("\\bve\\s+te\\s+ve\\b","vtv");Matcher ch=Pattern.compile("\\bvtv\\s*(1|2|3|4|mot|hai|ba|bon|tu)\\b").matcher(vtv);if(ch.find()){String value=ch.group(1);switch(value){case "mot":value="1";break;case "hai":value="2";break;case "ba":value="3";break;case "bon":case "tu":value="4";break;}return c(Kind.CHANNEL,value);}if(Pattern.compile("\\bvtv\\s*(?:5|6|7|8|9|nam|sau|bay|tam|chin)\\b").matcher(vtv).find())throw new IllegalArgumentException("Kênh này chưa được kiểm chứng. Hãy mở VTVgo để chọn kênh.");
        if(n.matches(".*(?:tang|to len|lon len|to hon|lon hon).*?(?:am luong|tieng|loa).*" )||n.matches(".*(?:tieng|am luong).*?(?:lon len|to len|to hon|lon hon).*" )||n.matches("^(?:to len|lon len|to hon|lon hon).*$"))return c(Kind.KEY,"volume_up");
        if(n.matches(".*(?:giam|nho lai|nho hon).*?(?:am luong|tieng|loa).*" )||n.matches(".*(?:tieng|am luong).*?(?:nho lai|nho hon).*" )||n.matches("^(?:nho lai|nho hon).*$"))return c(Kind.KEY,"volume_down");
        if(n.contains("tat tieng")||n.contains("im lang"))return c(Kind.KEY,"mute");if(n.contains("man hinh chinh")||n.contains("trang chu")||n.contains("ve home"))return c(Kind.KEY,"home");if(n.contains("quay lai")||n.contains("tro lai"))return c(Kind.KEY,"back");
        if(vtv.contains("vtvgo")||vtv.contains("vtv go")||vtv.matches(".*\\bvtv\\b.*"))return c(Kind.APP,"vtvgo");if(n.contains("netflix"))return c(Kind.APP,"netflix");if(n.contains("ch play")||n.contains("google play")||n.contains("cua hang play"))return c(Kind.APP,"play");if(n.contains("cai dat"))return c(Kind.APP,"settings");if(n.contains("dl tivi")||n.contains("dl tv"))return c(Kind.APP,"dltivi");
        if(n.contains("tam dung")||n.contains("tiep tuc"))return c(Kind.KEY,"play_pause");throw new IllegalArgumentException("Chưa hiểu yêu cầu. Thử nói: mở YouTube tìm chương trình…, mở VTV1 hoặc tăng âm lượng.");}
}
