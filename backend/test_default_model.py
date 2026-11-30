"""默认机型运行策略：三机沿用同一官方物理参数，实例及操纵状态仍独立。"""
import copy
import json
from pathlib import Path
import tempfile
import unittest

import numpy as np

from cluster_member import ManagedMember, validate_member
from config_validation import validate_cluster_config
from rotorpy.vehicles.crazyflie_params import quad_params
from run_lab import jsonable


ROOT = Path(__file__).resolve().parent
WORK = ROOT / 'results/default_model_tests'


class DefaultModelTests(unittest.TestCase):
    def setUp(self):
        WORK.mkdir(parents=True, exist_ok=True)
        self.directory = tempfile.TemporaryDirectory(dir=WORK)
        self.path = Path(self.directory.name).resolve()
        # 清理仅限测试自己创建的结果目录。
        self.assertTrue(self.path.is_relative_to(WORK.resolve()))
        self.config = json.loads((ROOT/'cluster_config.json').read_text('utf-8'))
        self.members = []

    def tearDown(self):
        for member in self.members:
            member.close()
        self.directory.cleanup()

    def member(self, spec, directory=None):
        instance = ManagedMember(spec, self.config['cluster_id'], None,
                                 directory or self.path/spec['device_id'])
        self.members.append(instance)
        return instance

    def test_all_members_use_official_physics_and_independent_state(self):
        validate_cluster_config(self.config)
        instances = [self.member(spec) for spec in self.config['members']]
        expected = {k: v for k, v in quad_params.items() if k != 'motor_noise_std'}
        for instance in instances:
            actual = {k: v for k, v in instance.core.params.items() if k != 'motor_noise_std'}
            self.assertEqual(jsonable(actual), jsonable(expected))
            self.assertEqual(instance.core.vehicle.mass, quad_params['mass'])
            self.assertEqual(instance.core.controller.mass, quad_params['mass'])
            # 沿用既有单机可复现试验设置，随机电机噪声为0，不作为真机测量值。
            self.assertEqual(instance.core.params['motor_noise_std'], 0.0)
        self.assertEqual(len({id(x.core.vehicle) for x in instances}), 3)
        self.assertEqual(len({id(x.core.controller) for x in instances}), 3)
        before = [x.core.get_state()['state']['x'] for x in instances]
        instances[0].core.set_motion(0.1, 0., 0., 0., 0.5)
        for _ in range(10):
            instances[0].core.step()
        self.assertGreater(instances[0].core.time_s, 0.)
        for i in (1, 2):
            self.assertEqual(instances[i].core.time_s, 0.)
            np.testing.assert_array_equal(instances[i].core.get_state()['state']['x'], before[i])

    def test_nondefault_scaling_rejected_before_instance_creation(self):
        for key in ('mass_scale', 'position_gain_scale'):
            for value in (0.9, 1.1, True, '1', float('nan'), float('inf'), 10**400):
                with self.subTest(key=key, value=str(value)[:20]):
                    spec = copy.deepcopy(self.config['members'][0])
                    spec['dynamics'][key] = value
                    with self.assertRaises(ValueError):
                        validate_member(spec)

    def test_legacy_experimental_parameter_file_is_not_loaded(self):
        spec = self.config['members'][0]
        folder = self.path/spec['device_id']
        folder.mkdir()
        # 评审版曾使用的参数文件不属于当前默认机型运行接口，不应改变模型。
        (folder/'dynamics_params.json').write_text('{"mass_kg": 9.0}', encoding='utf-8')
        instance = self.member(spec, folder)
        self.assertEqual(instance.core.params['mass'], quad_params['mass'])
        self.assertNotIn('dynamics_params', instance.state())

    def test_default_config_retains_three_distinct_start_positions(self):
        positions = [tuple(spec['dynamics']['hover_position_m']) for spec in self.config['members']]
        self.assertEqual(len(set(positions)), 3)
        for spec in self.config['members']:
            self.assertEqual(spec['dynamics']['mass_scale'], 1.0)


if __name__ == '__main__':
    unittest.main()
