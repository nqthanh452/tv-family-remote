package vn.familytv.remote;
public class ParserTest {
  static void eq(String s,String expected){String actual=CommandParser.parse(s).toString();if(!actual.equals(expected))throw new AssertionError(s+": "+actual+" != "+expected);}
  static void no(String s){try{CommandParser.parse(s);throw new AssertionError("Accepted "+s);}catch(IllegalArgumentException expected){}}
  public static void main(String[] a){
    eq("Mở YouTube","APP:youtube");eq("Mở YouTube đi", "APP:youtube");
    eq("Mở YouTube tìm bài hát Người Em Xa Quê đi", "YOUTUBE_SEARCH:Người Em Xa Quê");
    eq("Mở Youtube rồi tìm chương trình Thời sự 19h nhé","YOUTUBE_SEARCH:Thời sự 19h");
    eq("Tìm bài hát Người Em Xa Quê trên YouTube","YOUTUBE_SEARCH:Người Em Xa Quê");
    eq("Xem thời sự 19 giờ trên Youtube","YOUTUBE_SEARCH:thời sự 19 giờ");
    eq("YouTube bolero","YOUTUBE_SEARCH:bolero");
    eq("mo youtube tim bai hat Nguoi Em Xa Que","YOUTUBE_SEARCH:Nguoi Em Xa Que");
    eq("Mở VTV một cho mẹ","CHANNEL:1");eq("Mở VTV 3", "CHANNEL:3");eq("Xem vê tê vê hai", "CHANNEL:2");eq("VTV4","CHANNEL:4");eq("Mở VTVgo","APP:vtvgo");eq("mở vtv","APP:vtvgo");
    eq("Tăng âm lượng","KEY:volume_up");eq("To lên", "KEY:volume_up");eq("Giảm âm lượng", "KEY:volume_down");eq("Âm lượng nhỏ lại", "KEY:volume_down");eq("Tắt tiếng", "KEY:mute");eq("Mở màn hình chính", "KEY:home");eq("quay lại", "KEY:back");eq("Mở Netflix", "APP:netflix");eq("Mở CH Play", "APP:play");eq("mở cài đặt", "APP:settings");eq("mở dl tivi", "APP:dltivi");eq("tạm dừng", "KEY:play_pause");
    eq("https://www.youtube.com/watch?v=abcdefghijk", "YOUTUBE_VIDEO:abcdefghijk");eq("https://youtu.be/abcdefghijk", "YOUTUBE_VIDEO:abcdefghijk");eq("Mở Youtube @vtv24", "YOUTUBE_CHANNEL:/@vtv24");eq("https://www.youtube.com/@vtv24", "YOUTUBE_CHANNEL:/@vtv24");eq("mở chương trình thời sự 19 giờ trên Youtube", "YOUTUBE_SEARCH:thời sự 19 giờ");
    no("mở VTV9");no("rm -rf /");no("https://example.org/");no(" ");
    System.out.println("35 parser cases passed");
  }
}
