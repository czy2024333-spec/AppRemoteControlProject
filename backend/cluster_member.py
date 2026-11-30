"""每个成员拥有独立核心、输入会话、随机测量和发布配置，不打开单独网络控制口。"""
import copy
import json
import math
from pathlib import Path
import numpy as np
from app_server import SimulationService
from runtime_info import CLUSTER_BARRIER_PATH, IMPLEMENTATION_VERSION, identifier
from simulation_core import SimulationCore
from control_config import DEFAULT, update as update_control, validate as validate_control
from gnss import LocalGnssSimulator, validate_gnss_config


def validate_member(spec):
    if not isinstance(spec, dict) or set(spec) != {'device_id','dynamics','control','sensors','state'}:
        raise ValueError('成员需要device_id/dynamics/control/sensors/state，禁止未知字段')
    identifier(spec['device_id'])
    if not isinstance(spec['dynamics'], dict) or set(spec['dynamics'])-{'hover_position_m','mass_scale','position_gain_scale','sim_rate_hz'}:
        raise ValueError('仅允许设置初始位置、仿真步频及默认机型兼容字段')
    rate=spec['dynamics'].get('sim_rate_hz',100)
    if type(rate) is not int or not 50<=rate<=500: raise ValueError('成员sim_rate_hz必须为50至500的整数')
    for key in ('mass_scale','position_gain_scale'):
        value = spec['dynamics'].get(key, 1.)
        # 2026-11-29：实机参数尚未确认，运行服务固定沿用单机默认模型。
        # 保留旧字段但只接受1，既兼容现有报文，也防止注册接口绕过待评审机型策略。
        if type(value) not in (int,float) or value != 1.0:
            raise ValueError(key+'当前固定为1.0；机型参数与控制器调参仍待评审')
    pos = spec['dynamics'].get('hover_position_m', [0,0,1])
    if not isinstance(pos,list) or len(pos)!=3 or any(type(v) not in (float,int) or not math.isfinite(v) or abs(v)>1000 for v in pos) or not .3<=pos[2]<=10:
        raise ValueError('初始位置必须有效，高度0.3至10米')
    if not isinstance(spec['control'],dict): raise ValueError('control必须为配置对象')
    control = update_control(DEFAULT, spec['control']) if spec['control'] else copy.deepcopy(DEFAULT)
    sensors = spec['sensors']
    if not isinstance(sensors,dict) or set(sensors)!={'enabled','rate_hz','seed','position_std_m','velocity_std_m_s'}:
        raise ValueError('传感器字段不完整或包含未知字段')
    if type(sensors['enabled']) is not bool or type(sensors['seed']) is not int or not 0<=sensors['seed']<2**32:
        raise ValueError('传感器enabled/seed无效')
    for name,low,high in [('rate_hz',1,50),('position_std_m',0,1),('velocity_std_m_s',0,1)]:
        v = sensors[name]
        if type(v) not in (int,float) or not math.isfinite(v) or not low<=v<=high:
            raise ValueError('传感器'+name+'超出范围')
    state = spec['state']
    if not isinstance(state,dict) or set(state)!={'stream_hz'} or type(state['stream_hz']) is not int or not 10<=state['stream_hz']<=50:
        raise ValueError('状态stream_hz必须为10至50的整数')
    return copy.deepcopy(spec), control


class ManagedMember(SimulationService):
    def __init__(self, spec, cluster_id, tokens, directory, audit_sink=None, gnss_config=None):
        self.spec, control = validate_member(spec)
        self.cluster_id = cluster_id
        self.rng = np.random.default_rng(spec['sensors']['seed'])
        gnss_settings = validate_gnss_config({} if gnss_config is None else gnss_config)
        # 服从该成员的传感器启用设置和既有实例容量管理。
        gnss_settings['enabled'] = gnss_settings['enabled'] and self.spec['sensors']['enabled']
        self.gnss = LocalGnssSimulator(gnss_settings,seed=spec['sensors']['seed'])
        self.measurement = None
        self.next_measurement_s = 0.
        self.sensor_sequence = 0
        self._instance_config = None
        self._instance_config_version = None
        directory = Path(directory)
        directory.mkdir(parents=True, exist_ok=True)
        cfg = json.loads((Path(__file__).parent/'core/lab_config.json').read_text(encoding='utf-8'))
        cfg.update(spec['dynamics'])
        # 离线实验文件中的缩放设置不应改变已确认的服务运行机型。
        cfg['mass_scale'] = 1.0
        cfg['position_gain_scale'] = 1.0
        cfg_path = directory/'dynamics.json'
        cfg_path.write_text(json.dumps(cfg), encoding='utf-8')
        core = SimulationCore(cfg_path)
        control_path = directory/'control.json'
        # 各成员受限控制策略独立持久化；没有保存值时使用注册配置。
        persisted = control_path.exists()
        if persisted:
            control = validate_control(json.loads(control_path.read_text(encoding='utf-8')))
        super().__init__(core, tokens=tokens, config=control, config_path=control_path, audit_sink=audit_sink)
        self.control_config_origin = 'FILE' if persisted else 'REGISTRY'
        self.device_id = spec['device_id']
        self.audit_path = directory/'control_events.jsonl'
        self.publish()

    def build_state(self, raw):
        # 独立随机源只作用于测量，不污染动力学真值、控制反馈或其他实例。
        sensor = self.spec['sensors']
        sim_time = raw['time_s']
        if sensor['enabled'] and sim_time + 1e-9 >= self.next_measurement_s:
            truth = raw['state']
            self.sensor_sequence += 1
            self.measurement = dict(kind='SIMULATED_LOCAL_POSITION_VELOCITY', quality='SIMULATED',
                sequence=self.sensor_sequence, simulation_time_s=sim_time,
                position_m=(np.array(truth['x'])+self.rng.normal(0,sensor['position_std_m'],3)).tolist(),
                velocity_m_s=(np.array(truth['v'])+self.rng.normal(0,sensor['velocity_std_m_s'],3)).tolist(),
                position_std_m=sensor['position_std_m'], velocity_std_m_s=sensor['velocity_std_m_s'])
            # 绝对仿真时间节拍避免30Hz等不能整除100Hz的采样逐步降成25Hz。
            periods = math.floor(sim_time * sensor['rate_hz'] + 1e-8) + 1
            self.next_measurement_s = periods / sensor['rate_hz']
        # 兼容旧接口的 instance_config。配置版本变化时才创建新对象。
        if self._instance_config_version != self.config_version:
            config = copy.deepcopy(self.spec)
            config['control'] = copy.deepcopy(self.config)
            if self.gnss.config['enabled']:
                config['gnss'] = copy.deepcopy(self.gnss.config)
            self._instance_config = config
            self._instance_config_version = self.config_version
        state = super().build_state(raw)
        state.update(implementation_version=IMPLEMENTATION_VERSION, cluster_id=self.cluster_id,
            member_boot_id=self.boot_id, device_id=self.spec['device_id'], sensor_measurement=self.measurement,
            sensor_rate_hz=sensor['rate_hz'], control_config_origin=self.control_config_origin,
            instance_config=self._instance_config, state_stream_target_hz=self.spec['state']['stream_hz'])
        if self.gnss.config['enabled']:
            state['gnss_local_measurement'] = self.gnss.update(
                raw['state']['x'],sim_time,state['server_time_ms'])
        return state

    def execute(self, item):
        # 仅管理器内部调用；HTTP路由与批分发白名单均不暴露此路径。
        if item['path']==CLUSTER_BARRIER_PATH:
            if item['body']['protect']:
                self.core.protect(item['body']['reason'])
            else:
                self.core.stop()
            self.clear_selection(item['body']['reason'])
            self.new_epoch(item['body']['reason'])
            return {}
        return super().execute(item)

    def barrier(self, reason, protect=False):
        return self._submit(CLUSTER_BARRIER_PATH, dict(reason=reason,protect=protect), 'app')
