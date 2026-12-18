package org.retro.nokia;

import android.app.Activity;
import android.content.Intent;
import android.content.ContentUris;
import android.content.ContentResolver;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.ContactsContract;
import java.io.IOException;
import java.io.InputStream;
import android.media.AudioManager;
import android.os.*;
import android.telecom.*;
import android.view.*;
import android.widget.Toast;
import java.util.*;

import static android.view.KeyEvent.*;
import static android.telecom.Call.*;
import static org.retro.nokia.PhoneService.state;
import static org.retro.nokia.PhoneState.ringing;

/** Private call task. Leaving it never hangs up a call. */
@SuppressWarnings("deprecation")
public final class PhoneActivity extends Activity {
    enum Page { CALL, OPTIONS, AUDIO, KEYPAD, SIM, WAIT }
    static final String PAD="123456789*0#";
    static final class Item {
        final String text;
        final Runnable action;
        Item(String text,Runnable action) { this.text=text; this.action=action; }
    }

    PhoneService service;
    Call call;
    Page page=Page.CALL;
    final List<Item> items=new ArrayList<>();
    int selected;
    private int lastState=-1, toneKey=-1, sentTones;
    private PhoneFace face;
    private boolean keypad;
    private String photoNumber="";
    private int photoRequest;

    // Read a bounded Contacts thumbnail only when access is already granted.
    // Do not block Telecom, ask for a permission mid-call, or cache photos on disk.
    private void updatePhoto(String number) {
        if (number.equals(photoNumber)) return;
        photoNumber=number;
        face.photo(null);
        int request=++photoRequest;
        if (number.isEmpty() || checkSelfPermission(android.Manifest.permission.READ_CONTACTS)
                !=android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        ContentResolver resolver=getContentResolver();
        new Thread(()->{
            Uri lookup=Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI,Uri.encode(number));
            try (Cursor rows=resolver.query(lookup,new String[]{ContactsContract.PhoneLookup.CONTACT_ID},
                    null,null,null)) {
                if (rows==null || !rows.moveToFirst()) return;
                Uri contact=ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI,rows.getLong(0));
                try (InputStream stream=ContactsContract.Contacts.openContactPhotoInputStream(resolver,contact,false)) {
                    if (stream==null) return;
                    Bitmap bitmap=BitmapFactory.decodeStream(stream);
                    runOnUiThread(()->{
                        if (request==photoRequest && call!=null && !isDestroyed()) face.photo(bitmap);
                    });
                }
            } catch (IOException | RuntimeException unavailable) {
                // A missing thumbnail or revoked grant leaves the theme visible.
            }
        },"Caller photo").start();
    }
    private final Runnable timeout=this::stopTone;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (Build.VERSION.SDK_INT>=27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setVolumeControlStream(AudioManager.STREAM_VOICE_CALL);
        face=new PhoneFace(this);
        setContentView(face);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        face.setOnApplyWindowInsetsListener((v,i)->{
            if (Build.VERSION.SDK_INT>=28 && i.getDisplayCutout()!=null) {
                DisplayCutout d=i.getDisplayCutout();
                v.setPadding(d.getSafeInsetLeft(),d.getSafeInsetTop(),d.getSafeInsetRight(),d.getSafeInsetBottom());
            } else v.setPadding(0,0,0,0);
            return i;
        });
        if (saved==null) handle(getIntent());
    }
    @Override public void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handle(intent);
    }
    private void handle(Intent intent) {
        PhoneService s=PhoneService.current();
        if (s==null || s.primary()==null) { finish(); return; }
        if ("answer".equals(intent.getAction())) s.notificationAction(intent);
        keypad=intent.getBooleanExtra("keypad",false);
        call=null;
        if (s==service) changed();
    }

    @Override public void onStart() {
        super.onStart();
        service=PhoneService.current();
        if (service==null) { finish(); return; }
        service.screen=this;
        face.theme();
        changed();
    }
    @Override public void onPause() { stopTone(); super.onPause(); }
    @Override public void onStop() {
        if (service!=null && service.screen==this) service.screen=null;
        service=null;
        call=null;
        items.clear();
        updatePhoto("");
        super.onStop();
    }
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) stopTone();
    }

    void changed() {
        if (service==null || service.primary()==null) { finish(); return; }
        Call first=service.primary();
        if (!service.lines().contains(call) || ringing(state(first)) ||
                state(first)==STATE_SELECT_PHONE_ACCOUNT || state(call)!=lastState) {
            if (call!=first || lastState!=state(first)) {
                sentTones=0;
                stopTone();
                call=first;
                page=Page.CALL;
                selected=0;
            }
        }
        lastState=state(call);
        if (lastState==STATE_SELECT_PHONE_ACCOUNT) page=Page.SIM;
        else if (service.waiting(call)) page=Page.WAIT;
        else if (keypad && lastState==STATE_ACTIVE) page=Page.KEYPAD;
        keypad=false;
        rebuild();
    }

    private void page(Page value) {
        stopTone();
        if (value!=Page.KEYPAD) sentTones=0;
        page=value;
        selected=0;
        rebuild();
    }
    private void add(String text,Runnable action) { items.add(new Item(text,action)); }
    private void rebuild() {
        items.clear();
        Call c=call;
        switch (page) {
            case OPTIONS -> {
                Map<String,Runnable> routes=service.routes();
                if (state(c)==STATE_ACTIVE && c.getDetails().can(Details.CAPABILITY_MUTE))
                    add(service.muted()?"Unmute":"Mute",()->service.setMuted(!service.muted()));
                if (service.audio().equals("Speaker")) {
                    if (routes.containsKey("Earpiece")) add("Handset",routes.get("Earpiece"));
                } else if (routes.containsKey("Speaker")) add("Loudspeaker",routes.get("Speaker"));
                if (state(c)==STATE_ACTIVE) add("Send DTMF tones",()->page(Page.KEYPAD));
                if (state(c)==STATE_ACTIVE && c.getDetails().can(Details.CAPABILITY_HOLD))
                    add("Hold",c::hold);
                if (state(c)==STATE_HOLDING && c.getDetails().can(Details.CAPABILITY_HOLD))
                    add("Unhold",c::unhold);
                if (service.lines().size()>1) add("Other call",()->switchLine(1));
                if (!routes.isEmpty()) add("Audio output",()->page(Page.AUDIO));
                add("End call",()->service.end(c));
                add("Hide call",this::finish);
            }
            case AUDIO -> {
                service.routes().forEach(this::add);
                if (items.isEmpty()) page=Page.CALL;
            }
            case SIM -> {
                Bundle b=c.getDetails().getExtras();
                ArrayList<PhoneAccountHandle> accounts=b==null?null:b.getParcelableArrayList(Call.AVAILABLE_PHONE_ACCOUNTS);
                if (accounts!=null) for (PhoneAccountHandle handle:accounts) {
                    PhoneAccount account=null;
                    try { account=getSystemService(TelecomManager.class).getPhoneAccount(handle); }
                    catch (SecurityException ignored) {}
                    String label=account!=null && account.getLabel()!=null ?
                            account.getLabel().toString() : "SIM "+(items.size()+1);
                    add(label,()->c.phoneAccountSelected(handle,false));
                }
            }
            case WAIT -> {
                add("Send tones",()->service.postDial(c,true));
                add("Cancel tones",()->service.postDial(c,false));
            }
            default -> {}
        }
        selected=Math.min(selected,Math.max(0,items.size()-1));
        face.setContentDescription(PhoneState.label(state(c))+", "+PhoneService.name(c)+", "+
                String.join(", ",keys()));
        redraw();
    }

    private void redraw() {
        if (call==null || service==null) return;
        String other="";
        List<Call> lines=service.lines();
        if (lines.size()>1) {
            Call next=lines.get((lines.indexOf(call)+1)%lines.size());
            other=PhoneState.label(state(next))+" - "+PhoneService.name(next);
        }
        String[] rows=items.stream().map(i->i.text).toArray(String[]::new);
        if (page==Page.KEYPAD) rows=new String[]{"****************".substring(0,sentTones)};
        String number=PhoneService.number(call);
        updatePhoto(call.getDetails().hasProperty(Details.PROPERTY_CONFERENCE)?"":number);
        face.display(state(call),PhoneService.name(call),number,other,
                call.getDetails().getConnectTimeMillis(),service.muted(),service.audio(),
                page,rows,selected,keys());
    }

    String[] keys() {
        if (page==Page.SIM) return new String[]{"",items.isEmpty()?"":"Select","Cancel"};
        if (page==Page.WAIT) return new String[]{"","Select","Cancel"};
        if (page==Page.KEYPAD) return new String[]{"","","Back"};
        if (!items.isEmpty()) return new String[]{"","Select","Back"};
        if (ringing(state(call))) return new String[]{"Silence","Answer","Reject"};
        String center=state(call)==STATE_HOLDING ?
                (call.getDetails().can(Details.CAPABILITY_HOLD)?"Unhold":"") :
                call.getDetails().can(Details.CAPABILITY_MUTE)?(service.muted()?"Unmute":"Mute"):"";
        return new String[]{"Options",center,"End call"};
    }

    private void choose(int index) {
        if (index<0 || index>=items.size()) return;
        Runnable action=items.get(index).action;
        page(Page.CALL);
        action.run();
    }

    private void switchLine(int delta) {
        List<Call> lines=service.lines();
        if (lines.size()<2 || ringing(state(service.primary()))) return;
        call=lines.get(Math.floorMod(lines.indexOf(call)+delta,lines.size()));
        lastState=state(call);
        page(Page.CALL);
        changed();
    }

    void soft(int key) {
        if (call==null) return;
        if (page!=Page.CALL) {
            if (key==1) choose(selected);
            if (key==2) {
                if (page==Page.SIM) service.end(call);
                else if (page==Page.WAIT) choose(1);
                else page(Page.CALL);
            }
            return;
        }
        if (key==2) { service.end(call); return; }
        if (ringing(state(call))) {
            if (key==1) service.answer(call);
            else try { getSystemService(TelecomManager.class).silenceRinger(); }
            catch (SecurityException denied) {
                Toast.makeText(this,"Use volume key to silence",Toast.LENGTH_SHORT).show();
            }
        } else if (key==0) page(Page.OPTIONS);
        else if (state(call)==STATE_HOLDING) {
            if (call.getDetails().can(Details.CAPABILITY_HOLD)) call.unhold();
        } else if (call.getDetails().can(Details.CAPABILITY_MUTE)) service.setMuted(!service.muted());
    }

    @Override public void onBackPressed() {
        if (page==Page.CALL || page==Page.SIM) finish();
        else soft(2);
    }

    private void stopTone() {
        if (toneKey<0) return;
        face.removeCallbacks(timeout);
        if (service!=null) service.stopTone();
        toneKey=-1;
        face.invalidate();
    }
    void digit(int key,char digit) {
        if (call==null || state(call)!=STATE_ACTIVE) return;
        if (page!=Page.CALL && page!=Page.KEYPAD) return;
        stopTone();
        if (page!=Page.KEYPAD) page(Page.KEYPAD);
        service.play(call,digit);
        sentTones=Math.min(16,sentTones+1);
        redraw();
        toneKey=key;
        face.postDelayed(timeout,3000);
    }
    @Override public boolean onKeyUp(int key,KeyEvent e) {
        if (key==toneKey) { stopTone(); return true; }
        return super.onKeyUp(key,e);
    }
    @Override public boolean onKeyDown(int key,KeyEvent e) {
        if (call==null) return super.onKeyDown(key,e);
        boolean repeat=e.getRepeatCount()!=0;
        int ch=e.getUnicodeChar();
        if (key==KEYCODE_STAR || key==KEYCODE_NUMPAD_MULTIPLY) ch='*';
        else if (key==KEYCODE_POUND) ch='#';
        else if (ch!='*' && ch!='#') {
            if (key>=KEYCODE_0 && key<=KEYCODE_9) ch='0'+key-KEYCODE_0;
            else if (key>=KEYCODE_NUMPAD_0 && key<=KEYCODE_NUMPAD_9) ch='0'+key-KEYCODE_NUMPAD_0;
        }
        if (PAD.indexOf(ch)>=0) {
            if (!repeat && page==Page.OPTIONS && ch>='1' && ch<='9') choose(ch-'1');
            else if (!repeat) digit(key,(char)ch);
            return true;
        }
        switch (key) {
            case KEYCODE_CALL -> { if (!repeat) service.answer(call); }
            case KEYCODE_ENDCALL -> { if (!repeat) service.end(call); }
            case KEYCODE_SOFT_LEFT,KEYCODE_F1,KEYCODE_MENU -> { if (!repeat) soft(0); }
            case KEYCODE_DPAD_CENTER,KEYCODE_ENTER,KEYCODE_NUMPAD_ENTER -> { if (!repeat) soft(1); }
            case KEYCODE_SOFT_RIGHT,KEYCODE_F2,KEYCODE_BACK -> { if (!repeat) soft(2); }
            case KEYCODE_ESCAPE -> { if (!repeat) onBackPressed(); }
            case KEYCODE_DPAD_DOWN,KEYCODE_DPAD_UP,KEYCODE_DPAD_LEFT,KEYCODE_DPAD_RIGHT -> {
                int delta=(key==KEYCODE_DPAD_UP || key==KEYCODE_DPAD_LEFT)?-1:1;
                if (!items.isEmpty()) {
                    selected=Math.floorMod(selected+delta,items.size());
                    redraw();
                } else if (page==Page.CALL && !repeat) switchLine(delta);
            }
            default -> { return super.onKeyDown(key,e); }
        }
        return true;
    }
}
