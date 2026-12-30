package vn.edu.smartcard.agent;
import static vn.edu.smartcard.agent.AgentProtocol.*;
/** Mutations are never blindly retried. A disconnected issuance must be reconciled. */
public final class AgentLoop {
    private final BackendChannel backend;private final CardReaders readers;private final CardWorker worker;
    public AgentLoop(BackendChannel backend,CardReaders readers,CardWorker worker){this.backend=backend;this.readers=readers;this.worker=worker;}
    public void once()throws Exception{
        java.util.List<Reader> available;
        try{available=readers.list();}catch(javax.smartcardio.CardException e){available=java.util.List.of();}
        backend.post("heartbeat",new Heartbeat(available),Void.class);
        if(available.stream().noneMatch(Reader::present))return;
        Claim job=backend.post("claim",java.util.Map.of(),Claim.class);if(job==null)return;
        Result result;
        try{result=worker.execute(job,p->backend.post("jobs/"+job.id()+"/progress",p,Void.class));}
        catch(BackendChannel.BackendFailure e){throw e;}
        catch(Exception e){String code=e instanceof CardWorker.Failure f?f.code:e instanceof javax.smartcardio.CardException?"CARD_REMOVED":e instanceof java.io.IOException?"IO_FAILURE":"AGENT_FAILURE";result=new Result(job.nonce(),false,code,null,null,null,0);}
        backend.post("jobs/"+job.id()+"/complete",result,Object.class);
    }
}
