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
    enum Page { CALL, OPTIONS, AUDIO, NUMBER, KEYPAD, TONE_OPTIONS, SIM, WAIT, SUMMARY }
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
    private int lastState=-1, anchor=-1, volume=-1;
    private String copied="", notice="";
    private boolean marking,wasMuted;
    private PhoneService.Transfer pending;
    private final CallInput input=new CallInput();
    private PhoneFace face;
    private boolean keypad,resumed,silenced;
    private Call speakerAfterAnswer;
    private PhoneState.Timer timer=new PhoneState.Timer();
    private final Runnable dismissSummary=()->{ if (page==Page.SUMMARY) finish(); };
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
    private final Runnable hideNotice=()->{
        volume=-1;
        notice="";
        redraw();
    };
    private final ToneSequence tones=new ToneSequence(new ToneSequence.Output() {
        public boolean ready() {
            return resumed && hasWindowFocus() && page==Page.KEYPAD && service!=null &&
                    call!=null && state(call)==STATE_ACTIVE && service.lines().contains(call);
        }
        public void play(char symbol) { service.play(call,symbol); }
        public void stop() { if (service!=null) service.stopTone(); }
        public void after(int delay,Runnable tick) { face.postDelayed(tick,delay); }
        public void finished() { page(Page.CALL); }
    });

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
        clearInput();
        pending=keypad?s.take(intent.getStringExtra("transfer")):null;
        call=null;
        if (page==Page.SUMMARY) {
            service=s;
            service.screen=this;
        }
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
    @Override public void onResume() { super.onResume(); resumed=true; }
    @Override public void onPause() {
        resumed=false;
        cancelSending();
        super.onPause();
    }
    @Override public void onStop() {
        face.removeCallbacks(dismissSummary);
        clearInput();
        pending=null;
        if (page==Page.SUMMARY) finish();
        if (service!=null && service.screen==this) service.screen=null;
        service=null;
        call=null;
        speakerAfterAnswer=null;
        items.clear();
        updatePhoto("");
        super.onStop();
    }
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) cancelSending();
    }

    void changed() {
        if (service==null || service.primary()==null) {
            if (page!=Page.SUMMARY) ended();
            return;
        }
        face.removeCallbacks(dismissSummary);
        if (speakerAfterAnswer!=null) {
            if (!service.lines().contains(speakerAfterAnswer)) speakerAfterAnswer=null;
            else if (state(speakerAfterAnswer)==STATE_ACTIVE) {
                Runnable speaker=service.routes().get("Speaker");
                if (speaker!=null) { speakerAfterAnswer=null; speaker.run(); }
            }
        }
        Call first=service.primary();
        if (!service.lines().contains(call) || ringing(state(first)) ||
                state(first)==STATE_SELECT_PHONE_ACCOUNT || state(call)!=lastState) {
            if (call!=first || lastState!=state(first)) {
                clearInput();
                silenced=false;
                wasMuted=service.muted();
                if (call!=first) timer=new PhoneState.Timer();
                call=first;
                page=Page.CALL;
                selected=0;
            }
        }
        lastState=state(call);
        timer.observe(lastState,call.getDetails().getConnectTimeMillis(),
                System.currentTimeMillis(),SystemClock.elapsedRealtime());
        if (lastState==STATE_SELECT_PHONE_ACCOUNT) page=Page.SIM;
        else if (service.waiting(call)) { clearInput(); page=Page.WAIT; }
        else if (keypad && lastState==STATE_ACTIVE) {
            page=Page.KEYPAD;
            if (pending!=null && "tones".equals(pending.target()) && service.matches(call,pending.line()))
                input.setTones(pending.number());
        }
        pending=null;
        if (page==Page.CALL && lastState==STATE_ACTIVE && wasMuted && !service.muted())
            overlay(-1,"Unmuted");
        wasMuted=service.muted();
        keypad=false;
        rebuild();
    }

    private void ended() {
        clearInput();
        if (call==null || !timer.summarize(state(call),resumed && !isFinishing(),CallSettings.summary(this))) {
            finish();
            return;
        }
        String elapsed=PhoneState.duration(timer.durationMillis(SystemClock.elapsedRealtime()));
        call=null;
        items.clear();
        updatePhoto("");
        page=Page.SUMMARY;
        face.ended(elapsed);
        face.postDelayed(dismissSummary,5000);
    }

    private void page(Page value) {
        tones.cancel();
        if (value==Page.CALL) clearInput();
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
                if (ringing(state(c))) {
                    add("Loudspeaker",()->{ speakerAfterAnswer=c; service.answer(c); });
                    add("Answer",()->service.answer(c));
                    if (Comms.smsNumber(PhoneService.number(c))) add("Send message",()->launcher("message",PhoneService.number(c)));
                    add("Reject",()->service.end(c));
                    break;
                }
                boolean held=state(c)==STATE_HOLDING;
                boolean canHold=c.getDetails().can(Details.CAPABILITY_HOLD);
                boolean canMute=c.getDetails().can(Details.CAPABILITY_MUTE);
                boolean muted=service.muted();
                if (held || muted) speakerOption();
                if (!held && canHold) add("Hold",c::hold);
                if (!muted && canMute) add("Mute",()->service.setMuted(true));
                String typed=input.text();
                if (!typed.isEmpty()) {
                    add("Save",()->launcher("save",typed));
                    add("Add to contact",()->launcher("add",typed));
                }
                add("Contacts",()->launcher("contacts"));
                add("New call",()->launcher("dial",typed));
                add("Menu",()->launcher("menu"));
                add("Lock keypad",()->launcher("lock"));
                add("End call",()->service.end(c));
                if (!held) add("Send DTMF",()->{
                    input.setTones(typed.startsWith("+")?typed.substring(1):typed);
                    page(Page.KEYPAD);
                });
                if (!held && !muted) speakerOption();
                if (muted && canMute) add("Unmute",()->service.setMuted(false));
                if (held && canHold) add("Unhold",c::unhold);
                if (service.lines().size()>1) add("Other call",()->switchLine(1));
                if (service.routes().size()>2) add("Audio output",()->page(Page.AUDIO));
            }
            case TONE_OPTIONS -> {
                if (marking) {
                    add("Cut marked",()->copy(true));
                    add("Exit marking",this::unmark);
                } else {
                    add("Mark text",()->{ marking=true; page(Page.KEYPAD); });
                    add("Mark all",()->{ marking=true; anchor=0; input.move(CallInput.LIMIT); page(Page.KEYPAD); });
                    if (!copied.isEmpty()) add("Paste",()->{ input.paste(copied); page(Page.KEYPAD); });
                }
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
        face.editor(input.text(),input.cursor(),anchor,volume,notice);
        String number=PhoneService.number(call);
        updatePhoto(call.getDetails().hasProperty(Details.PROPERTY_CONFERENCE)?"":number);
        face.display(state(call),PhoneService.name(call),number,other,
                timer,service.muted(),service.audio(),
                page,rows,selected,keys());
    }

    String[] keys() {
        if (page==Page.SIM) return new String[]{"",items.isEmpty()?"":"Select","Cancel"};
        if (page==Page.WAIT) return new String[]{"","Select","Cancel"};
        if (page==Page.KEYPAD) {
            if (tones.sending()) return new String[]{"","","Stop"};
            if (marking) return anchor<0?new String[]{"","Start","Back"}:new String[]{"Options","Copy","Unmark"};
            return input.keys(true);
        }
        if (page==Page.NUMBER) return input.keys(false);
        if (!items.isEmpty()) return new String[]{"","Select",page==Page.OPTIONS && !ringing(state(call))?"Exit":"Back"};
        return PhoneState.keys(state(call),service.lines().size()>1,silenced,service.muted(),
                service.audio().equals("Speaker"));
    }

    private void launcher(String target) { launcher(target,""); }
    private void launcher(String target,String digits) {
        String token=service.prepare(call,target,digits);
        if (token==null) return;
        startActivity(new Intent(this,Home.class).setAction("org.retro.nokia.CALL_MENU")
                .putExtra("transfer",token).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }

    private void speakerOption() {
        add(service.audio().equals("Speaker")?"Handset":"Loudspeaker",this::speaker);
    }

    private void speaker() {
        Map<String,Runnable> routes=service.routes();
        Runnable route=service.audio().equals("Speaker")?
                routes.getOrDefault("Earpiece",routes.get("Headset")):routes.get("Speaker");
        if (route!=null) route.run();
        else page(Page.AUDIO);
    }

    private void silence() {
        if (silenced) return;
        try { getSystemService(TelecomManager.class).silenceRinger(); }
        catch (SecurityException denied) {
            Toast.makeText(this,"Use volume key to silence",Toast.LENGTH_SHORT).show();
        }
        silenced=true;
        rebuild();
    }

    private void choose(int index) {
        if (index<0 || index>=items.size()) return;
        Runnable action=items.get(index).action;
        if (page!=Page.TONE_OPTIONS) page(Page.CALL);
        action.run();
    }

    private void switchLine(int delta) {
        List<Call> lines=service.lines();
        if (lines.size()<2 || ringing(state(service.primary()))) return;
        call=lines.get(Math.floorMod(lines.indexOf(call)+delta,lines.size()));
        timer=new PhoneState.Timer();
        lastState=state(call);
        page(Page.CALL);
        changed();
    }

    void soft(int key) {
        if (call==null) return;
        if (page==Page.NUMBER || page==Page.KEYPAD) {
            if (tones.sending()) {
                if (key==2) page(Page.CALL);
                return;
            }
            if (marking) {
                if (key==2) unmark();
                else if (key==0 && anchor>=0) page(Page.TONE_OPTIONS);
                else if (key==1) {
                    if (anchor<0) { anchor=input.cursor(); rebuild(); }
                    else copy(false);
                }
                return;
            }
            if (key==0 && !input.empty()) page(page==Page.NUMBER?Page.OPTIONS:Page.TONE_OPTIONS);
            else if (key==2) {
                if (input.empty()) { page(Page.OPTIONS); return; }
                input.delete();
                if (input.empty() && page==Page.NUMBER) page(Page.CALL);
                else rebuild();
            } else if (key==1) {
                if (page==Page.NUMBER) launcher("save",input.text());
                else if (input.empty()) launcher("findTone");
                else if (tones.send(input.text())) rebuild();
            }
            return;
        }
        if (page!=Page.CALL) {
            if (key==1) choose(selected);
            if (key==2) {
                if (page==Page.SIM) service.end(call);
                else if (page==Page.WAIT) choose(1);
                else if (page==Page.TONE_OPTIONS) page(Page.KEYPAD);
                else if (page==Page.OPTIONS && !input.empty()) page(Page.NUMBER);
                else page(Page.CALL);
            }
            return;
        }
        if (ringing(state(call))) {
            if (key==1) service.answer(call);
            else if (service.lines().size()>1) {
                if (key==2) { silence(); finish(); }
            } else if (key==0) { silence(); page(Page.OPTIONS); }
            else if (silenced) service.end(call);
            else silence();
        } else if (PhoneState.outgoing(state(call))) {
            if (key==2) service.end(call);
        } else if (key==0) page(Page.OPTIONS);
        else if (key==1) launcher("menu");
        else if (state(call)==STATE_HOLDING) {
            if (call.getDetails().can(Details.CAPABILITY_HOLD)) call.unhold();
        } else if (service.muted()) service.setMuted(false);
        else speaker();
    }

    @Override public void onBackPressed() {
        if (page==Page.CALL || page==Page.SIM || page==Page.SUMMARY) finish();
        else soft(2);
    }

    private void unmark() {
        anchor=-1;
        marking=false;
        page(Page.KEYPAD);
    }
    private void copy(boolean cut) {
        String part=input.slice(anchor);
        if (!part.isEmpty()) {
            copied=part; // Private to this editor. Never put access codes on the system clipboard.
            if (cut) input.cut(anchor);
        }
        unmark();
    }
    private void clearInput() {
        tones.cancel();
        input.reset();
        marking=false;
        anchor=-1;
        copied="";
        face.removeCallbacks(hideNotice);
        volume=-1;
        notice="";
    }
    private void cancelSending() {
        if (tones.sending()) page(Page.CALL);
    }
    private void overlay(int bars,String message) {
        face.removeCallbacks(hideNotice);
        volume=bars;
        notice=message;
        face.postDelayed(hideNotice,2000);
        redraw();
    }
    private void volume(boolean up) {
        AudioManager audio=getSystemService(AudioManager.class);
        int stream=AudioManager.STREAM_VOICE_CALL;
        try {
            audio.adjustStreamVolume(stream,up?AudioManager.ADJUST_RAISE:AudioManager.ADJUST_LOWER,0);
            int min=Build.VERSION.SDK_INT>=28?audio.getStreamMinVolume(stream):0;
            overlay(CallOverlay.level(audio.getStreamVolume(stream),min,audio.getStreamMaxVolume(stream)),"");
        } catch (SecurityException unavailable) {
            Toast.makeText(this,"Volume unavailable",Toast.LENGTH_SHORT).show();
        }
    }
    private void digit(char digit) {
        if (state(call)!=STATE_ACTIVE && state(call)!=STATE_HOLDING) return;
        if (page==Page.CALL) page=Page.NUMBER;
        if (page!=Page.NUMBER && page!=Page.KEYPAD || marking || tones.sending()) return;
        input.insert(digit,page==Page.KEYPAD,SystemClock.uptimeMillis());
        rebuild();
    }
    @Override public boolean onKeyDown(int key,KeyEvent e) {
        boolean repeat=e.getRepeatCount()!=0;
        if (page==Page.SUMMARY) {
            switch (key) {
                case KEYCODE_DPAD_CENTER,KEYCODE_ENTER,KEYCODE_NUMPAD_ENTER,
                        KEYCODE_SOFT_RIGHT,KEYCODE_F2,KEYCODE_BACK,KEYCODE_ESCAPE,KEYCODE_ENDCALL -> {
                    if (!repeat) finish();
                    return true;
                }
            }
        }
        if (call==null) return super.onKeyDown(key,e);
        if (page==Page.CALL && PhoneState.anykey(state(call),key,repeat) && CallSettings.anykey(this)) {
            service.answer(call);
            return true;
        }
        if (volume>=0 || !notice.isEmpty()) {
            face.removeCallbacks(hideNotice);
            hideNotice.run();
        }
        if (page==Page.CALL && state(call)==STATE_ACTIVE &&
                (key==KEYCODE_VOLUME_UP || key==KEYCODE_VOLUME_DOWN)) {
            volume(key==KEYCODE_VOLUME_UP);
            return true;
        }
        if (repeat && e.getRepeatCount()==1 && (key==KEYCODE_SOFT_RIGHT || key==KEYCODE_F2
                || key==KEYCODE_BACK || key==KEYCODE_DEL) && !marking && !tones.sending()) {
            if (page==Page.NUMBER) page(Page.CALL);
            else if (page==Page.KEYPAD) { input.reset(); rebuild(); }
            return true;
        }
        int ch=e.getUnicodeChar();
        if (key==KEYCODE_STAR || key==KEYCODE_NUMPAD_MULTIPLY) ch='*';
        else if (key==KEYCODE_POUND) ch='#';
        else if (ch!='*' && ch!='#') {
            if (key>=KEYCODE_0 && key<=KEYCODE_9) ch='0'+key-KEYCODE_0;
            else if (key>=KEYCODE_NUMPAD_0 && key<=KEYCODE_NUMPAD_9) ch='0'+key-KEYCODE_NUMPAD_0;
        }
        if (PAD.indexOf(ch)>=0) {
            if (!repeat && (page==Page.OPTIONS || page==Page.TONE_OPTIONS) && ch>='1' && ch<='9') choose(ch-'1');
            else if (!repeat) digit((char)ch);
            return true;
        }
        switch (key) {
            case KEYCODE_CALL -> {
                if (!repeat && page==Page.NUMBER) launcher("newCall",input.text());
                else if (!repeat) service.answer(call);
            }
            case KEYCODE_DEL -> { if (!repeat && (page==Page.NUMBER || page==Page.KEYPAD)) soft(2); }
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
                } else if ((page==Page.NUMBER || page==Page.KEYPAD) && !tones.sending()) {
                    input.move(delta*((key==KEYCODE_DPAD_UP || key==KEYCODE_DPAD_DOWN)?CallInput.LIMIT:1));
                    redraw();
                } else if (page==Page.CALL && !repeat && state(call)==STATE_ACTIVE) {
                    if (key==KEYCODE_DPAD_RIGHT) launcher("calendar");
                    else if (key==KEYCODE_DPAD_LEFT) launcher("compose");
                    else volume(key==KEYCODE_DPAD_UP);
                }
            }
            default -> { return super.onKeyDown(key,e); }
        }
        return true;
    }
}
