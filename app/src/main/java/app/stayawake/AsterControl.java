package app.stayawake;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;

/** Only an explicit startActivityForResult from the signed Aster app may use this activity. */
public final class AsterControl extends Activity {
    private static final String ASTER="io.github.intensivefootcream.aster";
    private static final String SIGNER="bd109951a69bafdbd0519cc65bd67c799b021e79f4a006190193fabab8a1daf3";

    private boolean trusted(){
        if (!ASTER.equals(getCallingPackage())) return false;
        byte[] cert=new byte[32];
        for(int i=0;i<32;i++)cert[i]=(byte)Integer.parseInt(SIGNER.substring(i*2,i*2+2),16);
        return getPackageManager().hasSigningCertificate(ASTER,cert,PackageManager.CERT_INPUT_SHA256);
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        try{
            if(b!=null||!trusted())return;
            Intent in=getIntent();
            String command=in.getStringExtra("command");
            int minutes=in.getIntExtra("minutes",State.defaultMinutes(this));
            if(minutes<0 || minutes>1440)return;
            boolean running=State.isOn(this);
            if("toggle".equals(command))command=running?"off":"on";
            String message;
            if("status".equals(command))message=running?"On · "+State.remainingText(this):"Off";
            else if("on".equals(command)){
                AwakeService.start(this,minutes);
                message=minutes==0?"On until turned off":"On for "+minutes+" min";
            }else if("off".equals(command)){
                AwakeService.stop(this);
                message="Off";
            }else return;
            setResult(RESULT_OK,new Intent().putExtra("message",message));
        }catch(RuntimeException ignored){setResult(RESULT_CANCELED);}
        finally{finish();}
    }
}
