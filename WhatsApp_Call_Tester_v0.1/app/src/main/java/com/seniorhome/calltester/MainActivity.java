package com.seniorhome.calltester;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.ContactsContract;
import android.telephony.PhoneNumberUtils;
import android.telephony.TelephonyManager;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String VOICE = "vnd.android.cursor.item/vnd.com.whatsapp.voip.call";
    private static final String VIDEO = "vnd.android.cursor.item/vnd.com.whatsapp.video.call";
    private static final String WA = "com.whatsapp";
    private static final String WAB = "com.whatsapp.w4b";
    private static final int CONTACT_PERMISSION = 10, CALL_PERMISSION = 11, PICK = 12;
    private static final int INK = Color.rgb(20,41,35), GREEN = Color.rgb(19,120,93);
    private LinearLayout root;
    private TextView contactView, resultView, logView, statusView;
    private final StringBuilder logBuffer = new StringBuilder();
    private long contactId = -1;
    private String contactName = "", phone = "", lastTest = "";
    private boolean awaitingReturn = false, leftForTest = false;
    private long lastLaunch = -5000L;

    private static class Row {
        long id; String mime, data1, label, account;
        Row(long id, String mime, String data1, String label, String account) {
            this.id=id; this.mime=mime; this.data1=data1; this.label=label; this.account=account;
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            contactId=state.getLong("contactId",-1);
            contactName=state.getString("name","");
            phone=state.getString("phone","");
            lastTest=state.getString("lastTest","");
            awaitingReturn=state.getBoolean("awaitingReturn");
            leftForTest=state.getBoolean("leftForTest");
            logBuffer.append(state.getString("log",""));
        }
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18),dp(18),dp(18),dp(24));
        scroll.addView(root); setContentView(scroll);
        text("WA CALL TESTER  /  v0.1",12,GREEN,true);
        text("Uji panggilan langsung",27,INK,true);
        text("Pilih kontak, lalu uji apakah WhatsApp langsung menelepon tanpa menekan tombol tambahan.",15,INK,false);
        statusView=text("",14,INK,false);
        section("1  •  Kontak");
        contactView=text("",17,INK,true);
        button("Pilih nomor dari kontak",GREEN,v -> pickContact());
        button("Periksa ulang data WhatsApp",Color.rgb(66,87,82),v -> {
            if (needContactPermission()) return;
            inspect();
        });
        section("2  •  Metode panggilan");
        button("WhatsApp — Voice Call",GREEN,v -> testWhatsApp(VOICE));
        button("WhatsApp — Video Call",GREEN,v -> testWhatsApp(VIDEO));
        button("Telepon biasa — Direct Call",Color.rgb(42,83,145),v -> normalCall(true));
        button("Telepon biasa — Buka dialer",Color.rgb(66,87,82),v -> normalCall(false));
        text("Panggilan sungguhan mungkin dimulai dan dapat dikenai biaya. Uji dengan anggota keluarga yang sudah setuju.",13,INK,false);
        section("3  •  Hasil yang diamati");
        resultView=text("Belum ada uji.",15,INK,true);
        button("Berhasil — langsung memanggil",GREEN,v -> report("PASS: langsung memanggil tanpa tindakan tambahan"));
        button("Perlu menekan tombol / konfirmasi",Color.rgb(155,100,25),v -> report("PARTIAL: tindakan tambahan diperlukan"));
        button("Gagal / salah tujuan / tidak terjadi",Color.rgb(157,58,58),v -> report("FAIL: gagal, salah tujuan, atau tidak terjadi"));
        section("4  •  Diagnostic log");
        text("Log tidak mencatat nama, nomor telepon, atau isi chat. Hasil panggilan diisi secara manual.",13,INK,false);
        button("Salin log",Color.rgb(66,87,82),v -> {
            ClipboardManager cb=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            cb.setPrimaryClip(ClipData.newPlainText("WA Call Tester log",logBuffer.toString()));
            Toast.makeText(this,"Log disalin",Toast.LENGTH_SHORT).show();
        });
        button("Hapus log",Color.rgb(66,87,82),v -> {logBuffer.setLength(0); log("Log dibersihkan.");});
        logView=text(logBuffer.toString(),12,INK,false);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextIsSelectable(true);
        logView.setPadding(dp(12),dp(12),dp(12),dp(12));
        logView.setBackground(round(Color.WHITE,10));
        updateContact(); updateStatus();
        if (!lastTest.isEmpty()) resultView.setText("Uji terakhir: "+lastTest);
        if(state==null) {
            log("Android API "+Build.VERSION.SDK_INT+"; "+Build.MANUFACTURER+" "+Build.MODEL);
            log("WA: "+version(WA)+"; WA Business: "+version(WAB));
        }
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putLong("contactId",contactId); out.putString("name",contactName);
        out.putString("phone",phone); out.putString("lastTest",lastTest);
        out.putBoolean("awaitingReturn",awaitingReturn); out.putBoolean("leftForTest",leftForTest);
        out.putString("log",logBuffer.toString());
    }
    @Override protected void onPause() { super.onPause(); if(awaitingReturn) leftForTest=true; }
    @Override protected void onResume() {
        super.onResume();
        if(statusView!=null) updateStatus();
        if(awaitingReturn && leftForTest) {
            awaitingReturn=false; leftForTest=false;
            log("Kembali ke tester; status panggilan belum diketahui. Catat hasil secara manual.");
        }
    }
    private int dp(int n) {return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable round(int color,int radius) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private TextView text(String s,int sp,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if(bold) t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=dp(8);
        root.addView(t,p); return t;
    }
    private void section(String s) {
        TextView t=text(s,16,GREEN,true); t.setPadding(0,dp(14),0,0);
    }
    private void button(String s,int color,View.OnClickListener action) {
        Button b=new Button(this); b.setText(s); b.setTextSize(16); b.setAllCaps(false);
        b.setTextColor(Color.WHITE); b.setBackground(round(color,10)); b.setMinHeight(dp(56));
        b.setPadding(dp(12),dp(12),dp(12),dp(12)); b.setOnClickListener(action);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=dp(8); root.addView(b,p);
    }
    private void log(String s) {
        logBuffer.append(new SimpleDateFormat("HH:mm:ss",Locale.US).format(new Date())).append("  ").append(s).append('\n');
        if(logBuffer.length()>18000) logBuffer.delete(0,logBuffer.indexOf("\n",logBuffer.length()-16000)+1);
        if(logView!=null) logView.setText(logBuffer.toString());
    }
    private String version(String pkg) {
        try { PackageInfo info=getPackageManager().getPackageInfo(pkg,0); return info.versionName; }
        catch(PackageManager.NameNotFoundException e){return "tidak tersedia";}
    }
    private boolean granted(String permission) {return checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED;}
    private void updateStatus() {
        statusView.setText("Android "+Build.VERSION.RELEASE+" • WhatsApp: "+version(WA)
            +"\nBusiness: "+version(WAB)+" • Kontak: "+(granted(Manifest.permission.READ_CONTACTS)?"diizinkan":"belum diizinkan"));
    }
    private void updateContact() {
        contactView.setText(contactId<0?"Belum memilih kontak":contactName+"\n"+phone);
    }
    private void notice(String message) {
        new AlertDialog.Builder(this).setMessage(message).setPositiveButton("OK",null).show();
    }
    private boolean needContactPermission() {
        if(granted(Manifest.permission.READ_CONTACTS)) return false;
        requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},CONTACT_PERMISSION);
        return true;
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants) {
        super.onRequestPermissionsResult(code,permissions,grants);
        boolean ok=grants.length>0 && grants[0]==PackageManager.PERMISSION_GRANTED;
        log((code==CONTACT_PERMISSION?"READ_CONTACTS":"CALL_PHONE")+": "+(ok?"granted":"denied"));
        updateStatus();
        if(ok) {
            if(code==CONTACT_PERMISSION) pickContact();
            else notice("Izin telepon diberikan. Tekan tombol Direct Call sekali lagi untuk memulai uji.");
        } else notice("Izin ditolak. Anda dapat mengaktifkannya melalui Pengaturan Android > Aplikasi > WA Call Tester > Izin.");
    }
    private void pickContact() {
        if(needContactPermission()) return;
        Intent i=new Intent(Intent.ACTION_PICK,ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
        try {startActivityForResult(i,PICK);}
        catch(RuntimeException e) {log("Contact picker: "+e.getClass().getSimpleName()); notice("Pemilih kontak tidak tersedia.");}
    }
    @Override protected void onActivityResult(int req,int res,Intent data) {
        super.onActivityResult(req,res,data);
        if(req!=PICK || res!=RESULT_OK || data==null || data.getData()==null) return;
        Uri uri=data.getData();
        try(Cursor c=getContentResolver().query(uri,new String[]{
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER},null,null,null)) {
            if(c==null || !c.moveToFirst()) {notice("Data nomor tidak ditemukan.");return;}
            long candidateId=c.getLong(0); String candidateName=c.getString(1), candidatePhone=c.getString(2);
            if(candidateId<=0 || candidatePhone==null || candidatePhone.trim().isEmpty()) {notice("Nomor kontak tidak valid.");return;}
            contactId=candidateId; contactName=candidateName==null?"Kontak":candidateName; phone=candidatePhone;
            log("Kontak dipilih; memeriksa baris MIME.");
            updateContact(); inspect();
        } catch(RuntimeException e) {log("Contact query: "+e.getClass().getSimpleName());notice("Gagal membaca kontak.");}
    }
    private boolean ready() {
        if(contactId<0 || phone.isEmpty()) {notice("Pilih kontak terlebih dahulu.");return false;}
        return true;
    }
    private String accountType(long rawId) {
        try(Cursor c=getContentResolver().query(ContentUris.withAppendedId(ContactsContract.RawContacts.CONTENT_URI,rawId),
                new String[]{ContactsContract.RawContacts.ACCOUNT_TYPE},null,null,null)) {
            return c!=null && c.moveToFirst() && c.getString(0)!=null ? c.getString(0) : "";
        }
    }
    private ArrayList<Row> readRows() {
        if(!granted(Manifest.permission.READ_CONTACTS)) throw new SecurityException("READ_CONTACTS");
        ArrayList<Row> rows=new ArrayList<>();
        String[] cols={ContactsContract.Data._ID,ContactsContract.Data.MIMETYPE,
            ContactsContract.Data.DATA1,ContactsContract.Data.DATA3,ContactsContract.Data.RAW_CONTACT_ID};
        String selection=ContactsContract.Data.CONTACT_ID+"=? AND ("+ContactsContract.Data.MIMETYPE
            +"=? OR "+ContactsContract.Data.MIMETYPE+"=?)";
        try(Cursor c=getContentResolver().query(ContactsContract.Data.CONTENT_URI,cols,selection,
            new String[]{Long.toString(contactId),VOICE,VIDEO},null)) {
            if(c==null) throw new IllegalStateException("null cursor");
            while(c.moveToNext()) rows.add(new Row(c.getLong(0),c.getString(1),c.getString(2),c.getString(3),accountType(c.getLong(4))));
        }
        return rows;
    }
    private boolean numberMatches(Row r) {
        if(r.data1==null) return false;
        String candidate=r.data1.split("@",2)[0];
        // Reject arbitrary data instead of guessing a contact from its name.
        if(!candidate.matches("[+0-9 ()-]+")) return false;
        String a=PhoneNumberUtils.normalizeNumber(phone), b=PhoneNumberUtils.normalizeNumber(candidate);
        if(a.isEmpty() || b.isEmpty()) return false;
        if(a.equals(b) || a.replace("+","").equals(b.replace("+",""))) return true;
        // Convert local numbers to E.164 only when a country is known.
        TelephonyManager tm=(TelephonyManager)getSystemService(TELEPHONY_SERVICE);
        String iso="";
        try {if(tm!=null) iso=tm.getNetworkCountryIso();} catch(RuntimeException ignored) {}
        if(iso==null || iso.length()!=2) iso=Locale.getDefault().getCountry();
        if(iso.length()!=2) return false;
        iso=iso.toUpperCase(Locale.ROOT);
        try {
            String e164=PhoneNumberUtils.formatNumberToE164(phone,iso);
            String other=PhoneNumberUtils.formatNumberToE164(candidate.startsWith("+")?candidate:"+"+candidate,iso);
            return e164!=null && e164.equals(other);
        } catch(RuntimeException e) {return false;}
    }
    private String packageFor(Row r) {
        String a=r.account.toLowerCase(Locale.ROOT);
        return a.contains("w4b") || a.contains("business") ? WAB : WA;
    }
    private void inspect() {
        if(!ready()) return;
        try {
            ArrayList<Row> rows=readRows();
            int voice=0,video=0,matches=0;
            for(Row r:rows) {if(VOICE.equals(r.mime)) voice++; else video++; if(numberMatches(r)) matches++;}
            log("ContactsContract: voice="+voice+", video="+video+", nomor cocok="+matches);
            if(rows.isEmpty()) log("Tidak ditemukan MIME panggilan WA pada kontak terpilih. Periksa sinkronisasi / izin kontak WhatsApp.");
        } catch(RuntimeException e) {log("MIME query: "+e.getClass().getSimpleName()); notice("Gagal membaca data WhatsApp. Periksa izin kontak.");}
    }
    private void testWhatsApp(String mime) {
        if(!ready() || needContactPermission()) return;
        String mode=VOICE.equals(mime)?"WA Voice":"WA Video";
        ArrayList<Row> candidates=new ArrayList<>();
        try {for(Row r:readRows()) if(mime.equals(r.mime)) candidates.add(r);}
        catch(RuntimeException e) {fail(mode,"MIME query: "+e.getClass().getSimpleName());return;}
        if(candidates.isEmpty()) {
            fail(mode,"Tidak ada baris MIME untuk kontak ini. Periksa sinkronisasi kontak WhatsApp."); return;
        }
        ArrayList<Row> matched=new ArrayList<>();
        for(Row r:candidates) if(numberMatches(r)) matched.add(r);
        if(matched.size()==1) {launchWhatsApp(matched.get(0),mode);return;}
        // Ambiguous rows must be explicitly selected; no guess by contact name.
        ArrayList<Row> choices=matched.isEmpty()?candidates:matched;
        String[] labels=new String[choices.size()];
        for(int j=0;j<choices.size();j++) {
            Row r=choices.get(j);
            labels[j]=(packageFor(r).equals(WAB)?"Business":"WhatsApp")+" • "
                +(r.data1==null?"nomor tidak tersedia":r.data1)+"\n"+(r.label==null?"":r.label)
                +(numberMatches(r)?" (cocok)":" (belum terverifikasi)");
        }
        log(mode+": "+choices.size()+" baris memerlukan pilihan manual.");
        new AlertDialog.Builder(this).setTitle("Verifikasi tujuan panggilan")
            .setItems(labels,(d,j)->{
                Row row=choices.get(j);
                new AlertDialog.Builder(this).setMessage("Pastikan data ini milik "+contactName
                    +" ("+phone+"). Lanjutkan hanya jika yakin nomor benar.")
                    .setNegativeButton("Batal",null).setPositiveButton("Panggil",(x,y)->launchWhatsApp(row,mode)).show();
            }).setNegativeButton("Batal",null).show();
    }
    private void launchWhatsApp(Row row,String mode) {
        String pkg=packageFor(row);
        Uri uri=ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI,row.id);
        Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,row.mime).setPackage(pkg);
        log(mode+": ACTION_VIEW; MIME="+row.mime+"; package="+pkg+"; uri=contacts/data/[id disembunyikan]");
        launch(i,mode);
    }
    private void normalCall(boolean direct) {
        if(!ready()) return;
        if(direct && !granted(Manifest.permission.CALL_PHONE)) {
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE},CALL_PERMISSION);return;
        }
        String n=PhoneNumberUtils.normalizeNumber(phone);
        if(!n.matches("\\+?[0-9]+")) {notice("Nomor telepon tidak valid untuk uji ini.");return;}
        if(direct && n.length()<7) {notice("Gunakan nomor pribadi lengkap, bukan nomor darurat/layanan pendek.");return;}
        launch(new Intent(direct?Intent.ACTION_CALL:Intent.ACTION_DIAL,Uri.fromParts("tel",n,null)),
            direct?"Telepon Direct":"Dialer");
    }
    @android.annotation.SuppressLint("MissingPermission") // ACTION_CALL is pre-checked in normalCall().
    private void launch(Intent i,String mode) {
        long now=SystemClock.elapsedRealtime();
        if(now-lastLaunch<1800) {log("Klik berulang diabaikan.");return;}
        lastLaunch=now;
        lastTest=mode; resultView.setText("Uji terakhir: "+mode+" — menunggu observasi");
        try {
            android.content.ComponentName handler=i.resolveActivity(getPackageManager());
            log("Resolver: "+(handler==null?"tidak terlihat":handler.getPackageName()+"/"+handler.getClassName()));
            awaitingReturn=true; leftForTest=false;
            startActivity(i);
            log("Intent dikirim tanpa exception. Ini BUKAN bukti panggilan dimulai.");
        } catch(RuntimeException e) {
            awaitingReturn=false; leftForTest=false;
            fail(mode,e.getClass().getSimpleName()+" saat membuka intent. Periksa aplikasi dan izin.");
        }
    }
    private void fail(String mode,String reason) {
        lastTest=mode; resultView.setText(mode+" — gagal sebelum panggilan");
        log(mode+": "+reason); notice(reason);
    }
    private void report(String outcome) {
        if(lastTest.isEmpty()) {notice("Jalankan salah satu uji terlebih dahulu.");return;}
        log("Observasi pengguna ["+lastTest+"]: "+outcome);
        resultView.setText(lastTest+" — "+outcome);
    }
}
