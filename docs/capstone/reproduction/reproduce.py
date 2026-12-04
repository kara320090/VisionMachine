"""Verify the delivered data and reference models, or run the measured three-seed GPU comparison."""
import argparse,csv,hashlib,io,json,os,shutil,subprocess,sys,tempfile
from pathlib import Path
from zipfile import ZipFile
SIDE='e1f651f0f2a9ad3696c618dd6262aa2f93b7b0fb0fb2b7df7b35b550387cab22'
SPLIT='5aee4093c550316ae7bf4b0d40268210644e2627d52b8f3256038457e595b659'
CONFIG='cad6ce37b9026e8930e13f2a969cf9c40431b6ad983bce0d03e793564a6afd6a'
B0='7f5810bc96def8f7552d5b7e68d53c4786f81167d28291b21c0d90e1fca14934'
HERE=Path(__file__).resolve().parent
def hash_stream(f):
    h=hashlib.sha256()
    for block in iter(lambda:f.read(4*1024*1024),b''):h.update(block)
    return h.hexdigest()
def hash_file(p):
    with p.open('rb') as f:return hash_stream(f)
def examine(side,b0_weight):
    if hash_file(side)!=SIDE:raise ValueError('학습 데이터 ZIP SHA 불일치')
    if hash_file(b0_weight)!=B0:raise ValueError('B0 초기 가중치 SHA 불일치')
    with ZipFile(side) as z:
        config=z.read('configs/common.json');split=z.read('manifests/fixed_split.csv')
        assert hashlib.sha256(config).hexdigest()==CONFIG and hashlib.sha256(split).hexdigest()==SPLIT
        fixed=list(csv.DictReader(io.StringIO(split.decode('utf-8-sig'))))
        counts={label:sum(r['split']==label and (label=='train' or r['evaluation_representative'].lower()=='true') for r in fixed) for label in ('train','validation','test')}
        assert list(counts.values())==[34622,1898,1884]
        index=z.read('cache_sha256.txt');source=json.loads(z.read('contents.json'))
        assert hashlib.sha256(index).hexdigest()==source['sha256_of_cache_index']
        checked=0
        for line in index.decode().splitlines():
            digest,name=line.split('  ',1)
            with z.open(name) as f:
                if hash_stream(f)!=digest:raise ValueError('사진 SHA 불일치 '+name)
            checked+=1
        assert checked==38404
        for arch in ('mobilenet_v3_large-8738ca79.pth','resnet18-f37072fd.pth'):
            with z.open('weights/'+arch) as f:assert hash_stream(f).startswith(arch.split('-')[1][:8])
        for seed in (17,42,2026):
            prefix=f'runs/C_seed{seed}/';completed=json.loads(z.read(prefix+'completed.json'))
            with z.open(prefix+'checkpoints/best.pt') as f:assert hash_stream(f)==completed['best_checkpoint_sha256']
            assert completed['epochs']==30 and completed['config_sha256']==CONFIG and completed['split_sha256']==SPLIT
        return dict(status='PASS',input_sha256=SIDE,photos_checked=checked,split_counts=counts,archived_B0_seeds=[17,42,2026],initial_weights_checked=3,environment_file='reproducibility/requirements.lock.txt')
def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('mode',choices=['verify','prepare','train','refit-b0'])
    weights=p.add_mutually_exclusive_group(required=True)
    weights.add_argument('--school',type=Path,help='백본비교 부록이 들어 있는 학교 ZIP 해제 폴더')
    weights.add_argument('--b0-weight',type=Path,help='동일한 torchvision B0 초기 가중치')
    p.add_argument('--data',type=Path,required=True,help='별첨 학습 ZIP 경로')
    p.add_argument('--work',type=Path,help='학습 작업 폴더')
    args=p.parse_args()
    extras=args.school.resolve()/'보완분석/백본비교와_Android' if args.school else None
    if args.mode=='train' and extras is None:p.error('train에는 portable_train.py가 포함된 --school 폴더가 필요합니다.')
    b0_weight=args.b0_weight or extras/'source_reference/efficientnet_b0_rwightman-7f5810bc.pth'
    if args.mode!='verify' and not args.work:p.error('--work가 필요합니다.')
    if args.work and sys.platform.startswith('linux'):
        work=args.work.resolve()
        protected=[Path(n).resolve() for n in ('/home/data','/home/user/data')]
        if any(work==base or base in work.parents for base in protected):
            p.error('원 실험의 보호 자료 경로입니다. 학습 작업 폴더로 ~/capstone_review 아래의 새 폴더를 지정하세요. 데이터 ZIP은 현재 위치에 둘 수 있습니다.')
    report=examine(args.data,b0_weight);print(json.dumps(report,ensure_ascii=False),flush=True)
    if args.mode=='verify':return
    work=args.work.resolve();inputs=work/'inputs'
    old_stamp=work/'prepared.json';internal_stamp=inputs/'.release_prepared.json'
    stamp=internal_stamp if internal_stamp.exists() else old_stamp
    if args.mode=='prepare':
        work.mkdir(parents=True,exist_ok=True)
        if inputs.is_dir() and stamp.is_file() and json.loads(stamp.read_text('utf8'))==report:
            print('준비 완료',inputs);return
        if inputs.exists() or stamp.exists():raise SystemExit('기존 파일을 보존합니다. --work에 새 폴더를 지정하세요.')
        with tempfile.TemporaryDirectory(dir=work,prefix='prepare-') as tmp:
            staged=Path(tmp)/'inputs';staged.mkdir()
            with ZipFile(args.data) as z:z.extractall(staged)
            shutil.copyfile(b0_weight,staged/'weights/efficientnet_b0_rwightman-7f5810bc.pth')
            proof=staged/'.release_prepared.json';proof.write_text(json.dumps(report,ensure_ascii=False),'utf8')
            # Keep the proof and extracted inputs together across an interruption.
            legacy=Path(tmp)/'prepared.json';shutil.copyfile(proof,legacy)
            staged.rename(inputs);legacy.replace(old_stamp)
        print('고정 의존성',inputs/'reproducibility/requirements.lock.txt');return
    if not stamp.is_file() or json.loads(stamp.read_text('utf8'))!=report:raise SystemExit('같은 입력으로 prepare를 먼저 실행하세요.')
    if args.mode=='train':
        # A completed fit skips its training initialization. Restore the same numerical
        # mode before inference on a fresh process as on the original post-training pass.
        import runpy
        os.environ.setdefault('CUBLAS_WORKSPACE_CONFIG',':4096:8')
        sys.path.insert(0,str(inputs/'code'))
        from learning import seed_everything
        seed_everything(17)
        portable=extras/'portable_train.py'
        sys.argv=[str(portable),str(inputs),str(inputs/'weights'),str(work/'comparison')]
        runpy.run_path(str(portable),run_name='__main__')
        return
    # B0 follows the original single-network optimizer, scaler, augmentation and epoch scheduler.
    # A separate run folder preserves the three delivered reference checkpoints.
    from importlib import import_module
    sys.path.insert(0,str(inputs/'code'));train=import_module('train');learning=import_module('learning')
    import torch
    if not torch.cuda.is_available():raise SystemExit('CUDA GPU가 필요합니다.')
    fit=work/'b0_refit';(fit/'configs').mkdir(parents=True,exist_ok=True)
    cfg_path=inputs/'configs/common.json';shutil.copyfile(cfg_path,fit/'configs/common.json')
    split_path=inputs/'manifests/fixed_split.csv'
    if hash_file(cfg_path)!=CONFIG or hash_file(split_path)!=SPLIT:raise ValueError('준비한 분할 또는 설정 변경 감지')
    with split_path.open(encoding='utf-8-sig') as f:
        development=[r for r in csv.DictReader(f) if r['split']=='train' or (r['split']=='validation' and r['evaluation_representative'].lower()=='true')]
    assert len(development)==34622+1898
    cfg=json.loads(cfg_path.read_text('utf8'));assert train.code_hash()=='6ff3ca71d567a5a2d629cebfc6dd1fe2d89b364f420ff89eefe3e80b167a0329'
    cache=fit/'cache/torch/hub/checkpoints';cache.mkdir(parents=True,exist_ok=True)
    weights=inputs/'weights/efficientnet_b0_rwightman-7f5810bc.pth'
    assert hash_file(weights)==B0
    shutil.copyfile(weights,cache/weights.name)
    original_loader=learning.loader
    def relocated(rows,cfg,*args,**kwargs):
        cfg=dict(cfg,image_cache_root=dict(cfg['image_cache_root'],experiment_root=str(inputs)))
        return original_loader(rows,cfg,*args,**kwargs)
    learning.loader=relocated
    def frozen(location,main=False):
        assert main and location.resolve()==fit.resolve() and hash_file(fit/'configs/common.json')==CONFIG
        return cfg,development,{'split_sha256':SPLIT}
    train.load_protocol=frozen
    for seed in (17,42,2026):
        run=fit/'runs'/f'C_seed{seed}'
        if (run/'completed.json').exists():
            c=json.loads((run/'completed.json').read_text('utf8'))
            assert c['config_sha256']==CONFIG and c['split_sha256']==SPLIT and c['epochs']==30 and hash_file(run/'checkpoints/best.pt')==c['best_checkpoint_sha256']
            continue
        code=train.run(fit,'C',seed,phase='main',resume=(run/'checkpoints/last.pt').is_file())
        if code:raise SystemExit(code)
if __name__=='__main__':main()
