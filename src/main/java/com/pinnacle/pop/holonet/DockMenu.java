package com.pinnacle.pop.holonet;

import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.story.StoryWire;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

import static com.pinnacle.pop.holonet.Dockwire.*;

/** Pages send labels only. Bind the exact quoted terms to one visit and recheck eligibility on use. */
final class DockMenu {
    private record Reply(String label,Consumer<ServerPlayer> action) {}
    private record Page(int token,ResourceLocation world,long day,long expiry,List<Reply> replies) {}
    private static final Map<ServerPlayer,Page> OPEN=new WeakHashMap<>();
    private final List<Reply> replies=new ArrayList<>();
    private void option(String label,Consumer<ServerPlayer> action) { replies.add(new Reply(label,action)); }
    private void back() { option("Back to Dockwire",DockMenu::open); }
    private void send(ServerPlayer p,String scene,String title,String text,String goal) {
        int token=p.getRandom().nextInt();
        OPEN.put(p,new Page(token,p.level().dimension().location(),day(p),p.level().getGameTime()+2400,List.copyOf(replies)));
        new StoryWire.Page(token,scene,StoryWire.DOCK_CHANNEL+Credits.get(p)+" cr",title,text,goal,
                replies.stream().map(Reply::label).toList()).send(p);
    }
    static void clear(ServerPlayer p) { OPEN.remove(p); }
    static boolean choose(ServerPlayer p,int token,int index) {
        var menu=OPEN.get(p);
        if (menu==null || menu.token!=token) return false;
        clear(p);
        if (index<0 || index>=menu.replies.size() || !available(p)) return true;
        if (menu.expiry<p.level().getGameTime() || menu.day!=day(p) || !menu.world.equals(p.level().dimension().location())) {
            message(p,"Channel expired. Reopen Dockwire for current terms.");
            return true;
        }
        menu.replies.get(index).action.accept(p);
        return true;
    }
    static void open(ServerPlayer p) {
        var m=new DockMenu();
        var port=Port.here(p.level());
        var lot=Manifest.cargo(p);
        var mate=Shipmates.active(p);
        String job=port==null?"Find a port":PortWork.paid(p,port)?"Shift complete":PortWork.job(p,port).title;
        m.option("Dock job  /  "+job,s->job(s,""));
        m.option("Freight  /  "+(lot==null?"Browse routes":"Deliver to "+lot.to().title),DockMenu::freight);
        m.option("Crew  /  "+(mate==null?"Recruit a shipmate":mate.title+" • Trust "+Shipmates.trust(p,mate)),DockMenu::crew);
        m.option("The Quiet Manifest  /  "+(decision(p)>0?"Archive":echoes(p)+"/3 echoes"),DockMenu::trail);
        String body=port==null?"Look for a market on Tatooine, Coruscant, Naboo, Bespin, Geonosis, Kessel, Mandalore or Ilum."
                :port.address()+". "+PortWork.schedule(p.serverLevel())+" "+Reputation.promotion(p);
        m.send(p,"fleet",port==null?"Long range channel":port.title,body,
                "Shifts cleared  "+jobs(p)+"    •    Deliveries  "+runs(p));
    }
    static void job(ServerPlayer p,String line) {
        var port=Port.here(p.level());
        var m=new DockMenu();
        if (!atDock(p,port)) {
            m.back();
            m.send(p,"hunter","Out of range",port==null?"Land on a market world to take work.":"Meet the crew at "+port.address()+".","Approach on foot.");
            return;
        }
        var job=PortWork.job(p,port);
        String body=job.brief,goal="Reopen Dockwire or talk to a crew member.";
        if (PortWork.paid(p,port)) {
            body=data(p).getBoolean("side"+port)?"Crimson has your codes. Keep that between us.":"The union got your codes. Good to have you on the line.";
            goal="A new job opens next trading day.";
        } else if (PortWork.ready(p,port)) {
            body="The transponder is clean. The first hand to file today sets this port’s prices for the shift. "+Manifest.terms(p,port);
            goal="Choose a contact. Your standing will change.";
            m.option("Union  /  100 cr • Authority",s->PortWork.settle(s,port,false));
            m.option("Sell the codes  /  155 cr • Crimson",s->PortWork.settle(s,port,true));
        } else if (!PortWork.working(p,port)) {
            m.option("Take the shift",s->PortWork.start(s,port));
            goal="Finish before the shift rolls over in "+minutes(p)+".";
        } else if (job==PortWork.Job.CIPHER) {
            if (PortWork.witnesses(p,port)==7) {
                body="Two witnesses agree. Who copied the badge?";
                for (int i=0;i<3;i++) {
                    int role=i;
                    m.option("Accuse "+PortWork.name(port,i),s->PortWork.accuse(s,port,role));
                }
                goal="A wrong call means interviewing all three again.";
            } else goal=Integer.bitCount(PortWork.witnesses(p,port))+"/3 accounts. Right-click each crew member.";
        } else goal=PortWork.progress(p,port)+"/3  •  "+minutes(p)+" left. Close to continue.";
        m.back();
        m.send(p,"hunter",job.title,line.isEmpty()?body:line+"\n"+body,goal);
    }
    private static String minutes(ServerPlayer p) {
        return (1+(23999-p.server.overworld().getGameTime()%24000)/1200)+" min";
    }
    static void crew(ServerPlayer p) {
        var m=new DockMenu();
        var current=Shipmates.active(p);
        if (atDock(p,Port.here(p.level()))) for (var mate:Shipmates.Mate.values()) {
            if (current==mate) continue;
            int cost=Shipmates.cost(p,mate);
            String name=mate.title+(mate==Shipmates.Mate.TAVI?" • Medic":" • Pilot");
            m.option(name+"  /  "+(Shipmates.hired(p,mate)?"Recall":cost+" cr"),s->{
                var detail=new DockMenu();
                detail.option("Sign on  /  "+cost+" cr",player->Shipmates.sign(player,mate,cost));
                detail.option("Back to roster",DockMenu::crew);
                detail.send(s,"smuggler",mate.title,mate.description+(mate==Shipmates.Mate.TAVI?
                        " Prefers union work.":" Prefers Crimson work."),"One shipmate ashore at a time.");
            });
        }
        if (current!=null) m.option("Send "+current.title+" back to the ship",Shipmates::standDown);
        m.back();
        m.send(p,"smuggler","Ship’s company",Shipmates.voice(p),"Recruit at markets. Work together to earn trust.");
    }
    static void freight(ServerPlayer p) {
        var m=new DockMenu();
        var lot=Manifest.cargo(p);
        var port=Port.here(p.level());
        String text;
        if (lot!=null) {
            text=lot.from().goods+"  /  "+lot.from().title+" to "+lot.to().title+". Deliver at "+lot.to().address()+" for "+lot.pay()+" cr.";
            if (atDock(p,lot.to())) m.option("Hand over the cargo",Manifest::unload);
            m.option("Forfeit cargo…",s->{
                var confirm=new DockMenu();
                confirm.option("Keep the cargo",DockMenu::freight);
                confirm.option("Forfeit without refund",player->{
                    if (!lot.equals(Manifest.cargo(player))) return;
                    data(player).remove("cargo");
                    message(player,"Cargo forfeited.");
                });
                confirm.send(s,"smuggler","Break the seal?","Lose the cargo and your "+lot.cost()+" cr deposit. The origin stays booked this shift.","This cannot be undone.");
            });
        } else if (!atDock(p,port)) text=port==null?"Land at a market to see outbound freight.":"Find the freight desk at "+port.address()+".";
        else {
            text="One load per port each trading day. Authority 35 earns a 45 cr premium on legal runs. Crimson 35 opens unmarked contracts.";
            for (boolean crimson:new boolean[]{false,true}) {
                var q=Manifest.quote(p,port,crimson);
                if (q==null) continue;
                m.option((crimson?"Crimson":"Licensed")+"  /  "+q.to().title+" • "+q.cost()+" cr",s->{
                    var confirm=new DockMenu();
                    confirm.option("Load for "+q.cost()+" cr",player->Manifest.load(player,q));
                    confirm.option("Back to freight",DockMenu::freight);
                    confirm.send(s,"fleet",q.to().address(),q.summary(),"Travel is your responsibility.");
                });
            }
            if (m.replies.isEmpty()) text="No outbound loads here. Try another port or return in "+minutes(p)+".";
        }
        m.back();
        m.send(p,"fleet","Freight exchange",text,"Sealed cargo stays aboard until delivery or forfeiture.");
    }
    static void trail(ServerPlayer p) {
        var m=new DockMenu();
        boolean complete=echoes(p)==3;
        String body=complete?"The missing shift is alive. The original freight ledger is wired into Coil & Coupler on Coruscant’s Night Line. Enter the shop to send the recording."
                :"Sixteen workers vanished from a shipping log. Tune in on three worlds, in any order. Choose a signal for its location.";
        if (decision(p)!=0) body=decision(p)==1?"The families heard the voices. Their debts are gone.":"Crimson delivered sixteen new identities. The families still owe the debt.";
        else if (EchoTrail.relay(p)) m.option("Splice the recordings",DockMenu::finale);
        else if (!complete) m.option(EchoTrail.listening(p)?"Mute the receiver":"Tune in",EchoTrail::toggle);
        for (var tape:EchoTrail.Tape.values())
            m.option((tape.found(p)?"Replay  /  ":"Trace  /  ")+tape.port.title+" • "+tape.title,s->playback(s,tape));
        m.back();
        m.send(p,"vault","The Quiet Manifest",body,complete?"Coil & Coupler  •  X 0, Y -57, Z 14":echoes(p)+"/3  •  Receiver "+(EchoTrail.listening(p)?"on":"off"));
    }
    static void playback(ServerPlayer p,EchoTrail.Tape tape) {
        var m=new DockMenu();
        boolean known=tape.found(p);
        if (!known && !EchoTrail.listening(p)) m.option("Tune in",EchoTrail::toggle);
        m.option("Back to recordings",DockMenu::trail);
        m.send(p,tape.scene,tape.title,known?tape.text:tape.hint,known?
                (echoes(p)==3?"All voices recovered  •  Coil & Coupler":echoes(p)+"/3 echoes recovered"):tape.port.title+"  •  "+tape.mark(0).toShortString());
    }
    private static void finale(ServerPlayer p) {
        if (!EchoTrail.relay(p)) return;
        var m=new DockMenu();
        m.option("Broadcast to the union  /  300 cr",s->EchoTrail.transmit(s,false));
        m.option("Trust Crimson with the ledger  /  550 cr",s->EchoTrail.transmit(s,true));
        m.option("Disconnect for now",DockMenu::trail);
        m.send(p,"smuggler","Sixteen names","Tavi’s union can clear the debts in public. Nix’s contacts can erase every trail, leaving the families liable. The recorder has enough charge for one transmission.",
                "Permanent choice  •  Standing and crew trust will change.");
    }
    private DockMenu() {}
}
